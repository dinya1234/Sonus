package sonus.android.feature.manager.access

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.AccessEntry
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccessListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ManagerRepository>(relaxed = true)

    @Test
    fun `load fills entries`() = runTest {
        coEvery { repository.getAccessList("c1") } returns ApiResult.Success(listOf(entry()))

        val viewModel = AccessListViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(listOf("a1"), viewModel.state.value.entries.map { it.id })
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `blank name blocks network call`() = runTest {
        val viewModel = AccessListViewModel(repository)
        viewModel.onFullNameChange("   ")
        viewModel.save("c1")
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.fullNameError)
        coVerify(exactly = 0) { repository.createAccessEntry(any(), any(), any(), any()) }
    }

    @Test
    fun `save creates entry and clears form`() = runTest {
        coEvery { repository.getAccessList("c1") } returns ApiResult.Success(emptyList())
        val created = entry(id = "a2", fullName = "Новый Гость")
        coEvery { repository.createAccessEntry("c1", "Новый Гость", "+7 900", "VIP") } returns
            ApiResult.Success(created)

        val viewModel = AccessListViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onFullNameChange("Новый Гость")
        viewModel.onPhoneChange("+7 900")
        viewModel.onNoteChange("VIP")
        viewModel.save("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("a2"), state.entries.map { it.id })
        assertEquals("", state.fullName)
        assertNull(state.editingId)
        assertNotNull(state.message)
        coVerify(exactly = 1) {
            repository.createAccessEntry("c1", "Новый Гость", "+7 900", "VIP")
        }
    }

    @Test
    fun `edit existing entry sends update`() = runTest {
        coEvery { repository.getAccessList("c1") } returns ApiResult.Success(listOf(entry()))
        val updated = entry().copy(fullName = "Иван Обновлённый")
        coEvery {
            repository.updateAccessEntry("c1", "a1", "Иван Обновлённый", "", "")
        } returns ApiResult.Success(updated)

        val viewModel = AccessListViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.startEdit(entry())
        viewModel.onFullNameChange("Иван Обновлённый")
        viewModel.onPhoneChange("")
        viewModel.onNoteChange("")
        viewModel.save("c1")
        advanceUntilIdle()

        assertEquals("Иван Обновлённый", viewModel.state.value.entries.single().fullName)
        coVerify(exactly = 1) {
            repository.updateAccessEntry("c1", "a1", "Иван Обновлённый", "", "")
        }
    }

    @Test
    fun `delete removes entry`() = runTest {
        coEvery { repository.getAccessList("c1") } returns ApiResult.Success(listOf(entry()))
        coEvery { repository.deleteAccessEntry("c1", "a1") } returns ApiResult.Success(Unit)

        val viewModel = AccessListViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.delete("c1", "a1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.entries.isEmpty())
    }

    @Test
    fun `api error shown in action banner`() = runTest {
        coEvery { repository.getAccessList("c1") } returns ApiResult.Success(emptyList())
        coEvery { repository.createAccessEntry("c1", "Гость", "", "") } returns
            ApiResult.Error(UiError(ErrorKind.FORBIDDEN))

        val viewModel = AccessListViewModel(repository)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onFullNameChange("Гость")
        viewModel.save("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.actionError?.kind)
        assertFalse(viewModel.state.value.isSaving)
    }

    private fun entry(id: String = "a1", fullName: String = "Иван Гость") = AccessEntry(
        id = id,
        fullName = fullName,
        phone = "+7 900",
        note = "VIP",
        used = false,
    )
}
