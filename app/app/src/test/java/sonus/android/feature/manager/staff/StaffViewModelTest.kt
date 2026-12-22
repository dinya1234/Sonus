package sonus.android.feature.manager.staff

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.StaffMember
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ManagerRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load fills staff and hides manager role from non admin`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getStaff("c1") } returns ApiResult.Success(listOf(member()))

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("e1"), state.staff.map { it.id })
        assertFalse(state.availableRoles.contains(ConcertRules.ROLE_MANAGER))
        assertFalse(state.isAdmin)
        assertNull(state.error)
    }

    @Test
    fun `admin sees manager role`() = runTest {
        every { sessionManager.currentUser } returns user(isAdmin = true)
        coEvery { repository.getStaff("c1") } returns ApiResult.Success(emptyList())

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.availableRoles.contains(ConcertRules.ROLE_MANAGER))
        assertTrue(viewModel.canEditRole(ConcertRules.ROLE_MANAGER))
        assertTrue(viewModel.canRemove(ConcertRules.ROLE_MANAGER))
        assertTrue(viewModel.canEditRole(ConcertRules.ROLE_SCAN))
    }

    @Test
    fun `non admin cannot assign change or remove manager role`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getStaff("c1") } returns
            ApiResult.Success(listOf(member(role = ConcertRules.ROLE_MANAGER)))

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()
        assertFalse(viewModel.canEditRole(ConcertRules.ROLE_MANAGER))
        assertFalse(viewModel.canRemove(ConcertRules.ROLE_MANAGER))

        viewModel.onUserSelected(
            DirectoryUser(id = "u9", fullName = "Пётр Петров", email = "petr@example.com"),
        )
        viewModel.onRoleSelected(ConcertRules.ROLE_MANAGER)
        viewModel.assign("c1")
        viewModel.changeRole("c1", "e1", ConcertRules.ROLE_SCAN)
        viewModel.remove("c1", "e1")
        advanceUntilIdle()

        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.actionError?.kind)
        coVerify(exactly = 0) { repository.assignStaff(any(), any(), any()) }
        coVerify(exactly = 0) { repository.updateStaffRole(any(), any(), any()) }
        coVerify(exactly = 0) { repository.removeStaff(any(), any()) }
    }

    @Test
    fun `search selects user then assign appends member`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getStaff("c1") } returns ApiResult.Success(emptyList())
        val found = DirectoryUser(id = "u9", fullName = "Пётр Петров", email = "petr@example.com")
        coEvery { repository.searchUsers("Пётр") } returns ApiResult.Success(listOf(found))
        val assigned = member(id = "e9", userId = "u9", userName = "Пётр Петров")
        coEvery { repository.assignStaff("c1", "u9", "SCAN") } returns ApiResult.Success(assigned)

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onQueryChange("Пётр")
        viewModel.search()
        advanceUntilIdle()
        assertEquals(listOf("u9"), viewModel.state.value.searchResults.map { it.id })

        viewModel.onUserSelected(found)
        viewModel.onRoleSelected("SCAN")
        viewModel.assign("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("e9"), state.staff.map { it.id })
        assertNull(state.selectedUser)
        assertEquals("", state.query)
        assertNotNull(state.message)
        coVerify(exactly = 1) { repository.assignStaff("c1", "u9", "SCAN") }
    }

    @Test
    fun `change role and remove update list`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getStaff("c1") } returns ApiResult.Success(listOf(member()))
        coEvery { repository.updateStaffRole("c1", "e1", "MERCH") } returns
            ApiResult.Success(member().copy(role = "MERCH"))
        coEvery { repository.removeStaff("c1", "e1") } returns ApiResult.Success(Unit)

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.changeRole("c1", "e1", "MERCH")
        advanceUntilIdle()
        assertEquals("MERCH", viewModel.state.value.staff.single().role)

        viewModel.remove("c1", "e1")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.staff.isEmpty())
        coVerify(exactly = 1) { repository.removeStaff("c1", "e1") }
    }

    @Test
    fun `load error is displayed`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getStaff("c1") } returns
            ApiResult.Error(UiError(ErrorKind.NETWORK))

        val viewModel = StaffViewModel(repository, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)
    }

    private fun user(isAdmin: Boolean = false) = User(
        id = "u1",
        email = "user@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isAdmin = isAdmin,
    )

    private fun member(
        id: String = "e1",
        userId: String = "u1",
        userName: String = "Иван Иванов",
        role: String = ConcertRules.ROLE_SCAN,
    ) = StaffMember(
        id = id,
        userId = userId,
        userName = userName,
        email = "user@example.com",
        role = role,
        status = "ACTIVE",
    )
}
