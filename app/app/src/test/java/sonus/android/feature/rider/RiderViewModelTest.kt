package sonus.android.feature.rider

import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.DashboardRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.data.repository.RiderRepository
import sonus.android.domain.model.DashboardConcert
import sonus.android.domain.model.DashboardRiderSummary
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.Employment
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.domain.model.Rider
import sonus.android.domain.model.RiderItem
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
class RiderViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val riders = mockk<RiderRepository>(relaxed = true)
    private val dashboard = mockk<DashboardRepository>(relaxed = true)
    private val profile = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load uses dashboard editable flag for active employment`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profile.getEmployments() } returns ApiResult.Success(listOf(employment()))
        coEvery { dashboard.getDashboard("e1") } returns ApiResult.Success(dashboard(editable = true))
        coEvery { riders.getRider("c1") } returns ApiResult.Success(rider())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canEdit)
        assertEquals("r1", viewModel.state.value.rider?.id)
        assertFalse(viewModel.state.value.riderMissing)
        assertNull(viewModel.state.value.error)
        coVerify(exactly = 1) { dashboard.getDashboard("e1") }
    }

    @Test
    fun `global admin can edit without employment dashboard`() = runTest {
        every { sessionManager.currentUser } returns user(isAdmin = true)
        coEvery { profile.getEmployments() } returns ApiResult.Success(emptyList())
        coEvery { riders.getRider("c1") } returns ApiResult.Success(rider())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canEdit)
        coVerify(exactly = 0) { dashboard.getDashboard(any()) }
    }

    @Test
    fun `rider not found is empty state without error`() = runTest {
        allowManager()
        coEvery { riders.getRider("c1") } returns ApiResult.Error(
            UiError(ErrorKind.NOT_FOUND, code = RiderViewModel.CODE_RIDER_NOT_FOUND),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.error)
        assertNull(state.rider)
        assertTrue(state.riderMissing)
        assertTrue(state.canEdit)
        assertEquals(false, state.isLoading)
        coVerify(exactly = 0) { dashboard.getDashboard(any()) }
    }

    @Test
    fun `other not found code stays an error`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profile.getEmployments() } returns ApiResult.Success(emptyList())
        coEvery { riders.getRider("c1") } returns ApiResult.Error(
            UiError(ErrorKind.NOT_FOUND, code = "CONCERT_NOT_FOUND"),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.NOT_FOUND, viewModel.state.value.error?.kind)
        assertFalse(viewModel.state.value.riderMissing)
    }

    @Test
    fun `item form validates name and quantity before network call`() = runTest {
        allowManager()
        stubRider()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onItemNameChange("  ")
        viewModel.onItemQuantityChange("0")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.error_field_required), viewModel.state.value.nameError)
        assertEquals(
            UiText.Res(R.string.rider_invalid_quantity),
            viewModel.state.value.quantityError,
        )
        coVerify(exactly = 0) { riders.createItem(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { riders.updateItem(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `create item trims name and reloads rider`() = runTest {
        allowManager()
        stubRider()
        coEvery { riders.createItem("c1", "Вода", "  ", 12, "шт") } returns
            ApiResult.Success(item(name = "Вода", quantity = 12, unit = "шт"))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onItemNameChange("  Вода  ")
        viewModel.onItemDescriptionChange("  ")
        viewModel.onItemQuantityChange(" 12 ")
        viewModel.onItemUnitChange("шт")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.rider_item_created), viewModel.state.value.message)
        assertNull(viewModel.state.value.editingId)
        assertEquals("", viewModel.state.value.itemName)
        assertFalse(viewModel.state.value.isSaving)
        coVerify(exactly = 1) { riders.createItem("c1", "Вода", "  ", 12, "шт") }
        coVerify(exactly = 2) { riders.getRider("c1") }
    }

    @Test
    fun `edit sends update endpoint and reloads rider`() = runTest {
        allowManager()
        stubRider()
        coEvery { riders.updateItem("c1", "i1", "Сок", "", 2, "") } returns
            ApiResult.Success(item(name = "Сок", quantity = 2, unit = ""))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.startEdit(item())
        assertEquals("i1", viewModel.state.value.editingId)
        viewModel.onItemNameChange("Сок")
        viewModel.onItemQuantityChange("2")
        viewModel.onItemUnitChange("")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.rider_item_updated), viewModel.state.value.message)
        coVerify(exactly = 1) { riders.updateItem("c1", "i1", "Сок", "", 2, "") }
        coVerify(exactly = 2) { riders.getRider("c1") }
    }

    @Test
    fun `delete reloads rider`() = runTest {
        allowManager()
        stubRider()
        coEvery { riders.deleteItem("c1", "i1") } returns ApiResult.Success(Unit)

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.deleteItem("i1")
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.rider_item_deleted), viewModel.state.value.message)
        coVerify(exactly = 1) { riders.deleteItem("c1", "i1") }
        coVerify(exactly = 2) { riders.getRider("c1") }
    }

    @Test
    fun `purchase toggles flag and reloads rider`() = runTest {
        allowManager()
        coEvery { riders.getRider("c1") } returnsMany listOf(
            ApiResult.Success(rider(purchased = false)),
            ApiResult.Success(rider(purchased = true)),
        )
        coEvery { riders.setPurchased("c1", "i1", true) } returns
            ApiResult.Success(item(purchased = true))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.setPurchased("i1", true)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.rider?.items?.single()?.purchased == true)
        assertEquals(UiText.Res(R.string.rider_purchase_done), viewModel.state.value.message)
        assertFalse(viewModel.state.value.isSaving)
        coVerify(exactly = 1) { riders.setPurchased("c1", "i1", true) }
        coVerify(exactly = 2) { riders.getRider("c1") }
    }

    @Test
    fun `confirm and complete update status and show messages`() = runTest {
        allowManager()
        coEvery { riders.getRider("c1") } returnsMany listOf(
            ApiResult.Success(rider("DRAFT")),
            ApiResult.Success(rider("CONFIRMED")),
        )
        coEvery { riders.confirm("c1") } returns ApiResult.Success(rider("CONFIRMED"))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.confirm()
        advanceUntilIdle()

        assertEquals("CONFIRMED", viewModel.state.value.rider?.status)
        assertEquals(UiText.Res(R.string.rider_confirmed), viewModel.state.value.message)
        coVerify(exactly = 1) { riders.confirm("c1") }
        coVerify(exactly = 2) { riders.getRider("c1") }

        coEvery { riders.getRider("c1") } returns ApiResult.Success(rider("COMPLETED"))
        coEvery { riders.complete("c1") } returns ApiResult.Success(rider("COMPLETED"))
        viewModel.complete()
        advanceUntilIdle()

        assertEquals("COMPLETED", viewModel.state.value.rider?.status)
        assertEquals(UiText.Res(R.string.rider_completed), viewModel.state.value.message)
        coVerify(exactly = 1) { riders.complete("c1") }
    }

    @Test
    fun `not editable code becomes readable action error`() = runTest {
        allowManager()
        stubRider()
        coEvery { riders.confirm("c1") } returns ApiResult.Error(
            UiError(ErrorKind.FORBIDDEN, code = RiderViewModel.CODE_NOT_EDITABLE),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.confirm()
        advanceUntilIdle()

        assertEquals(
            UiText.Res(R.string.rider_not_editable),
            viewModel.state.value.actionError?.message,
        )
        assertEquals(
            RiderViewModel.CODE_NOT_EDITABLE,
            viewModel.state.value.actionError?.code,
        )
        assertFalse(viewModel.state.value.isSaving)
                coVerify(exactly = 1) { riders.getRider("c1") }
    }

    @Test
    fun `manual refresh reloads rider`() = runTest {
        allowManager()
        stubRider()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 2) { riders.getRider("c1") }
        assertNull(viewModel.state.value.error)
    }

    private fun viewModel() = RiderViewModel(
        riderRepository = riders,
        dashboardRepository = dashboard,
        profileRepository = profile,
        sessionManager = sessionManager,
    )

    private fun allowManager() {
        every { sessionManager.currentUser } returns user(isManager = true)
        coEvery { profile.getEmployments() } returns ApiResult.Success(emptyList())
    }

    private fun stubRider() {
        coEvery { riders.getRider("c1") } returns ApiResult.Success(rider())
    }

    private fun user(isManager: Boolean = false, isAdmin: Boolean = false) = User(
        id = "u1",
        email = "ivan@example.com",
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

    private fun dashboard(editable: Boolean) = EmploymentDashboard(
        employmentId = "e1",
        role = "MANAGER",
        status = "ACTIVE",
        concert = concert(),
        rider = DashboardRiderSummary(
            exists = true,
            status = "DRAFT",
            itemsTotal = 1,
            itemsPurchased = 0,
            itemsRemaining = 1,
            editable = editable,
        ),
    )

    private fun concert() = DashboardConcert(
        id = "c1",
        title = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "DRAFT",
    )

    private fun rider(status: String = "DRAFT", purchased: Boolean = false) = Rider(
        id = "r1",
        concertId = "c1",
        status = status,
        items = listOf(item(purchased = purchased)),
        createdBy = DirectoryUser("u1", "Иван Иванов"),
    )

    private fun item(
        id: String = "i1",
        name: String = "Вода",
        quantity: Int = 24,
        unit: String = "бутылка",
        purchased: Boolean = false,
    ) = RiderItem(
        id = id,
        name = name,
        quantity = quantity,
        unit = unit,
        purchased = purchased,
    )
}
