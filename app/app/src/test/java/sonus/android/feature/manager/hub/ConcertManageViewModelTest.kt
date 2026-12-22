package sonus.android.feature.manager.hub

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ManagerRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.Employment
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
class ConcertManageViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val manager = mockk<ManagerRepository>(relaxed = true)
    private val concerts = mockk<ConcertRepository>(relaxed = true)
    private val profile = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load fills concert stats and allows manager`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.canManage)
        assertEquals("c1", state.concert?.id)
        assertEquals("pinned", state.pinnedText)
        assertEquals(10, state.stats?.ticketsTotal)
        assertEquals(listOf("PUBLISHED", "CANCELLED"), state.availableStatuses)
        assertNull(state.error)
    }

    @Test
    fun `manual refresh reloads stats`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        assertEquals(4, viewModel.state.value.stats?.ticketsScanned)

        val refreshed = stats().copy(ticketsScanned = 9, ticketsRemaining = 1)
        coEvery { manager.getStats("c1") } returns ApiResult.Success(refreshed)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(9, viewModel.state.value.stats?.ticketsScanned)
        coVerify(exactly = 2) { manager.getStats("c1") }
    }

    @Test
    fun `load without rights sets forbidden`() = runTest {
        stubLoad(user = null, status = "DRAFT")

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertFalse(viewModel.state.value.canManage)
        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.error?.kind)
    }

    @Test
    fun `active concert role grants access`() = runTest {
        stubLoad(user = user(), status = "PUBLISHED", employments = listOf(employment()))
        coEvery { manager.getStats("c1") } returns ApiResult.Success(stats())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canManage)
        assertEquals(listOf("COMPLETED", "CANCELLED"), viewModel.state.value.availableStatuses)
    }

    @Test
    fun `disallowed transition is skipped`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.changeStatus("c1", "COMPLETED")
        advanceUntilIdle()

        coVerify(exactly = 0) { manager.changeStatus(any(), any()) }
    }

    @Test
    fun `allowed transition updates concert`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")
        val published = concert().copy(status = "PUBLISHED")
        coEvery { manager.changeStatus("c1", "PUBLISHED") } returns ApiResult.Success(published)

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.changeStatus("c1", "PUBLISHED")
        advanceUntilIdle()

        assertEquals("PUBLISHED", viewModel.state.value.concert?.status)
        assertNotNull(viewModel.state.value.message)
        coVerify(exactly = 1) { manager.changeStatus("c1", "PUBLISHED") }
    }

    @Test
    fun `save pinned trims values`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")
        coEvery {
            manager.updatePinnedInfo("c1", any(), any())
        } returns ApiResult.Success(concert())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onPinnedTextChange(" 新问题  ")
        viewModel.onContactsChange("  +7 900  ")
        viewModel.savePinned("c1")
        advanceUntilIdle()

        coVerify(exactly = 1) { manager.updatePinnedInfo("c1", "新问题", "+7 900") }
    }

    @Test
    fun `save error shown in action banner`() = runTest {
        stubLoad(user = user(isManager = true), status = "DRAFT")
        coEvery { manager.changeStatus("c1", "PUBLISHED") } returns
            ApiResult.Error(UiError(ErrorKind.CONFLICT))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.changeStatus("c1", "PUBLISHED")
        advanceUntilIdle()

        assertEquals(ErrorKind.CONFLICT, viewModel.state.value.actionError?.kind)
        assertFalse(viewModel.state.value.isSaving)
    }

    private fun viewModel() = ConcertManageViewModel(manager, concerts, profile, sessionManager)

    private fun stubLoad(
        user: User?,
        status: String,
        employments: List<Employment> = emptyList(),
    ) {
        every { sessionManager.currentUser } returns user
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert().copy(status = status))
        coEvery { profile.getEmployments() } returns ApiResult.Success(employments)
        coEvery { manager.getStats("c1") } returns ApiResult.Success(stats())
    }

    private fun user(isManager: Boolean = false, isAdmin: Boolean = false) = User(
        id = "u1",
        email = "user@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isManager = isManager,
        isAdmin = isAdmin,
    )

    private fun employment() = Employment(
        id = "e1",
        concertId = "c1",
        concertTitle = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        role = "MANAGER",
        status = "ACTIVE",
    )

    private fun concert() = Concert(
        id = "c1",
        title = "Rock",
        pinnedText = "pinned",
        contacts = "contacts",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "DRAFT",
    )

    private fun stats() = ConcertStats(
        concertId = "c1",
        ticketsTotal = 10,
        ticketsScanned = 4,
        ticketsRemaining = 6,
        accessListTotal = 5,
        accessListChecked = 2,
        accessListRemaining = 3,
    )
}
