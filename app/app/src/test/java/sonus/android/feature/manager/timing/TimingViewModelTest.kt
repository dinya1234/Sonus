package sonus.android.feature.manager.timing

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.TimingEntry
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ManagerRepository>(relaxed = true)

    @Test
    fun `load fills entries`() = runTest {
        coEvery { repository.getTiming("c1") } returns ApiResult.Success(listOf(timing()))

        val viewModel = TimingViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(listOf("t1"), viewModel.state.value.entries.map { it.id })
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `invalid form blocks network call`() = runTest {
        val viewModel = TimingViewModel(repository)
        viewModel.onTitleChange("Двери")
        viewModel.onStartsAtChange("вчера")
        viewModel.save("c1")
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.startsAtError)
        coVerify(exactly = 0) {
            repository.createTiming(any(), any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun `save creates entry and keeps sort order`() = runTest {
        coEvery { repository.getTiming("c1") } returns ApiResult.Success(listOf(timing(sortOrder = 5)))
        val created = timing(id = "t2", title = "Выступление", sortOrder = 2)
        coEvery {
            repository.createTiming(
                "c1", "Выступление", "", "OTHER", "2026-05-20T19:00:00Z", "", 2,
            )
        } returns ApiResult.Success(created)

        val viewModel = TimingViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onTitleChange("Выступление")
        viewModel.onStartsAtChange("2026-05-20T19:00:00Z")
        viewModel.onSortOrderChange("2")
        viewModel.save("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("t2", "t1"), state.entries.map { it.id })
        assertEquals("", state.title)
        assertNotNull(state.message)
        coVerify(exactly = 1) {
            repository.createTiming(
                "c1", "Выступление", "", "OTHER", "2026-05-20T19:00:00Z", "", 2,
            )
        }
    }

    @Test
    fun `edit existing entry sends update`() = runTest {
        coEvery { repository.getTiming("c1") } returns ApiResult.Success(listOf(timing()))
        val updated = timing().copy(title = "Двери открыты")
        coEvery {
            repository.updateTiming(
                "c1", "t1", "Двери открыты", "", "OTHER",
                "2026-05-20T18:00:00Z", "", 1,
            )
        } returns ApiResult.Success(updated)

        val viewModel = TimingViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.startEdit(timing())
        viewModel.onTitleChange("Двери открыты")
        viewModel.save("c1")
        advanceUntilIdle()

        assertEquals("Двери открыты", viewModel.state.value.entries.single().title)
        assertNull(viewModel.state.value.editingId)
    }

    @Test
    fun `delete removes entry`() = runTest {
        coEvery { repository.getTiming("c1") } returns ApiResult.Success(listOf(timing()))
        coEvery { repository.deleteTiming("c1", "t1") } returns ApiResult.Success(Unit)

        val viewModel = TimingViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.delete("c1", "t1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.entries.isEmpty())
    }

    @Test
    fun `api error shown in action banner`() = runTest {
        coEvery { repository.getTiming("c1") } returns ApiResult.Success(emptyList())
        coEvery {
            repository.createTiming(any(), any(), any(), any(), any(), any(), any())
        } returns ApiResult.Error(UiError(ErrorKind.CONFLICT))

        val viewModel = TimingViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onTitleChange("Двери")
        viewModel.onStartsAtChange("2026-05-20T18:00:00Z")
        viewModel.save("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.CONFLICT, viewModel.state.value.actionError?.kind)
    }

    private fun timing(
        id: String = "t1",
        title: String = "Двери",
        sortOrder: Int = 1,
    ) = TimingEntry(
        id = id,
        title = title,
        type = "OTHER",
        startsAt = "2026-05-20T18:00:00Z",
        sortOrder = sortOrder,
    )
}
