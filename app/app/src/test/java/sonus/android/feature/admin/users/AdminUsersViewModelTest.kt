package sonus.android.feature.admin.users

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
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
class AdminUsersViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<AdminRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load filters users locally and keeps current user id`() = runTest {
        every { sessionManager.currentUser } returns user(id = "u1", isAdmin = true)
        coEvery { repository.getUsers() } returns ApiResult.Success(
            listOf(user(id = "u1"), user(id = "u2", firstName = "Пётр", lastName = "Петров")),
        )

        val viewModel = AdminUsersViewModel(repository, sessionManager)
        advanceUntilIdle()

        assertEquals("u1", viewModel.state.value.currentUserId)
        assertEquals(2, viewModel.state.value.visibleUsers.size)
        viewModel.onQueryChange("пётр")
        assertEquals(listOf("u2"), viewModel.state.value.visibleUsers.map { it.id })
        coVerify(exactly = 1) { repository.getUsers() }
    }

    @Test
    fun `manager flag toggle replaces user in both lists`() = runTest {
        every { sessionManager.currentUser } returns user(isAdmin = true)
        coEvery { repository.getUsers() } returns ApiResult.Success(listOf(user(id = "u2")))
        coEvery { repository.setManager("u2", true) } returns
            ApiResult.Success(user(id = "u2", isManager = true))

        val viewModel = AdminUsersViewModel(repository, sessionManager)
        advanceUntilIdle()
        viewModel.setManager("u2", true)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.users.single().isManager)
        assertTrue(viewModel.state.value.visibleUsers.single().isManager)
        assertNull(viewModel.state.value.actionError)
        coVerify(exactly = 1) { repository.setManager("u2", true) }
    }

    @Test
    fun `block confirmation updates user and self block is rejected locally`() = runTest {
        every { sessionManager.currentUser } returns user(id = "u1", isAdmin = true)
        coEvery { repository.getUsers() } returns
            ApiResult.Success(listOf(user(id = "u1"), user(id = "u2")))
        coEvery { repository.setBlocked("u2", true) } returns
            ApiResult.Success(user(id = "u2", isBlocked = true))

        val viewModel = AdminUsersViewModel(repository, sessionManager)
        advanceUntilIdle()

        viewModel.requestBlockToggle(viewModel.state.value.users.first { it.id == "u1" })
        viewModel.confirmBlockToggle()
        advanceUntilIdle()
        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.actionError?.kind)
        coVerify(exactly = 0) { repository.setBlocked("u1", any()) }

        viewModel.requestBlockToggle(viewModel.state.value.users.first { it.id == "u2" })
        assertTrue(viewModel.state.value.pendingBlockUser?.id == "u2")
        viewModel.confirmBlockToggle()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.users.first { it.id == "u2" }.isBlocked)
        assertNull(viewModel.state.value.pendingBlockUser)
        coVerify(exactly = 1) { repository.setBlocked("u2", true) }
    }

    @Test
    fun `load error is shown and retry refreshes`() = runTest {
        every { sessionManager.currentUser } returns user(isAdmin = true)
        coEvery { repository.getUsers() } returnsMany listOf(
            ApiResult.Error(UiError(ErrorKind.NETWORK)),
            ApiResult.Success(listOf(user())),
        )

        val viewModel = AdminUsersViewModel(repository, sessionManager)
        advanceUntilIdle()
        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)
        assertFalse(viewModel.state.value.isLoading)

        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(1, viewModel.state.value.users.size)
        coVerify(exactly = 2) { repository.getUsers() }
    }

    private fun user(
        id: String = "u1",
        firstName: String = "Иван",
        lastName: String = "Иванов",
        isAdmin: Boolean = false,
        isManager: Boolean = false,
        isBlocked: Boolean = false,
    ) = User(
        id = id,
        email = "$id@example.com",
        firstName = firstName,
        lastName = lastName,
        isAdmin = isAdmin,
        isManager = isManager,
        isBlocked = isBlocked,
    )
}
