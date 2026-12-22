package sonus.android.feature.manager.tickets

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.TicketImportResult
import sonus.android.domain.model.TicketRow
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TicketImportViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ManagerRepository>(relaxed = true)

    @Test
    fun `invalid json shows parse error without network`() = runTest {
        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange("{broken}")
        viewModel.import("c1")
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.parseError)
        assertNull(viewModel.state.value.result)
        coVerify(exactly = 0) { repository.importTickets(any(), any()) }
    }

    @Test
    fun `empty array shows parse error`() = runTest {
        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange("[]")
        viewModel.import("c1")
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.parseError)
        coVerify(exactly = 0) { repository.importTickets(any(), any()) }
    }

    @Test
    fun `more than 5000 tickets shows parse error without network`() = runTest {
        val raw = (1..5001).joinToString(prefix = "[", postfix = "]") {
            """{"number":"$it","qrCode":"QR-$it"}"""
        }
        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange(raw)
        viewModel.import("c1")
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.parseError)
        coVerify(exactly = 0) { repository.importTickets(any(), any()) }
    }

    @Test
    fun `valid json imports tickets and shows result`() = runTest {
        coEvery { repository.importTickets("c1", any()) } returns
            ApiResult.Success(TicketImportResult("c1", imported = 2, skipped = 0))

        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange(
            """[{"number":"1","qrCode":"QR-1"},{"number":"2","qrCode":"QR-2"}]""",
        )
        viewModel.import("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(2, state.result?.imported)
        assertNull(state.parseError)
        assertNull(state.error)
        coVerify(exactly = 1) { repository.importTickets("c1", any()) }
    }

    @Test
    fun `local skipped added to server result and not sent`() = runTest {
        coEvery { repository.importTickets("c1", any()) } returns
            ApiResult.Success(TicketImportResult("c1", imported = 2, skipped = 1))

        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange(
            """[null,{"number":"1","qrCode":"QR-1"},{"number":"1","qrCode":"QR-2"},{"number":"2","qrCode":"QR-2"}]""",
        )
        viewModel.import("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(2, state.result?.imported)
        assertEquals(3, state.result?.skipped)
        val tickets = slot<List<TicketRow>>()
        coVerify(exactly = 1) { repository.importTickets("c1", capture(tickets)) }
        assertEquals(listOf("1", "2"), tickets.captured.map { it.number })
    }

    @Test
    fun `all rows skipped does not call api`() = runTest {
        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange("""[null,null]""")
        viewModel.import("c1")
        advanceUntilIdle()

        assertEquals(0, viewModel.state.value.result?.imported)
        assertEquals(2, viewModel.state.value.result?.skipped)
        coVerify(exactly = 0) { repository.importTickets(any(), any()) }
    }

    @Test
    fun `api error shown after import`() = runTest {
        coEvery { repository.importTickets("c1", any()) } returns
            ApiResult.Error(UiError(ErrorKind.CONFLICT))

        val viewModel = TicketImportViewModel(repository)
        viewModel.onJsonChange("""[{"number":"1","qrCode":"QR-1"}]""")
        viewModel.import("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.CONFLICT, viewModel.state.value.error?.kind)
        assertNull(viewModel.state.value.result)
    }
}
