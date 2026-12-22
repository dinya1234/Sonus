package sonus.android.feature.admin.concerts

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminConcertsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<AdminRepository>(relaxed = true)

    @Test
    fun `load appends next page without duplicates`() = runTest {
        coEvery { repository.getConcerts(0, 20) } returns ApiResult.Success(
            ConcertPage(
                items = listOf(concert("c1")),
                page = 0,
                totalElements = 2,
                totalPages = 2,
                hasNext = true,
            ),
        )
        coEvery { repository.getConcerts(1, 20) } returns ApiResult.Success(
            ConcertPage(
                items = listOf(concert("c2"), concert("c1")),
                page = 1,
                totalElements = 2,
                totalPages = 2,
            ),
        )

        val viewModel = AdminConcertsViewModel(repository)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.hasNext)

        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("c1", "c2"), viewModel.state.value.concerts.map { it.id })
        assertFalse(viewModel.state.value.hasNext)
        coVerify(exactly = 1) { repository.getConcerts(0, 20) }
        coVerify(exactly = 1) { repository.getConcerts(1, 20) }
    }

    @Test
    fun `confirmed delete removes concert and decrements total`() = runTest {
        coEvery { repository.getConcerts(0, 20) } returns ApiResult.Success(
            ConcertPage(
                items = listOf(concert("c1"), concert("c2")),
                page = 0,
                totalElements = 2,
                totalPages = 1,
            ),
        )
        coEvery { repository.deleteConcert("c1") } returns ApiResult.Success(Unit)

        val viewModel = AdminConcertsViewModel(repository)
        advanceUntilIdle()
        viewModel.requestDelete(concert("c1"))
        assertEquals("c1", viewModel.state.value.pendingDelete?.id)

        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("c2"), viewModel.state.value.concerts.map { it.id })
        assertEquals(1L, viewModel.state.value.totalElements)
        assertNull(viewModel.state.value.pendingDelete)
        coVerify(exactly = 1) { repository.deleteConcert("c1") }
    }

    @Test
    fun `load error and delete error are displayed separately`() = runTest {
        coEvery { repository.getConcerts(0, 20) } returns ApiResult.Success(
            ConcertPage(items = listOf(concert("c1")), page = 0, totalElements = 1, totalPages = 1),
        )
        coEvery { repository.deleteConcert("c1") } returns
            ApiResult.Error(UiError(ErrorKind.CONFLICT))

        val viewModel = AdminConcertsViewModel(repository)
        advanceUntilIdle()
        viewModel.requestDelete(concert("c1"))
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(ErrorKind.CONFLICT, viewModel.state.value.actionError?.kind)
        assertEquals(1, viewModel.state.value.concerts.size)
        assertNull(viewModel.state.value.error)
    }

    private fun concert(id: String) = Concert(
        id = id,
        title = "Концерт $id",
        city = "Москва",
        venue = "Клуб",
        startsAt = "2026-06-12T18:00:00Z",
        status = "PUBLISHED",
    )
}
