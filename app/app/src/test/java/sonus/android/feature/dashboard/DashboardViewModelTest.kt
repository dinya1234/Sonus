package sonus.android.feature.dashboard

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.DashboardRepository
import sonus.android.domain.model.DashboardConcert
import sonus.android.domain.model.DashboardCounts
import sonus.android.domain.model.DashboardRiderSummary
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Rule

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<DashboardRepository>(relaxed = true)

    @Test
    fun `load keeps role sections and concert info`() = runTest {
        coEvery { repository.getDashboard("e1") } returns ApiResult.Success(dashboard())

        val viewModel = DashboardViewModel(repository)
        viewModel.load("e1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("e1", state.dashboard?.employmentId)
        assertEquals("MANAGER", state.dashboard?.role)
        assertEquals("Rock", state.dashboard?.concert?.title)
        assertEquals(40, state.dashboard?.tickets?.done)
        assertEquals(2, state.dashboard?.rider?.itemsPurchased)
        assertNull(state.error)
        assertEquals(false, state.isLoading)
        coVerify(exactly = 1) { repository.getDashboard("e1") }
    }

    @Test
    fun `error is shown and refresh retries`() = runTest {
        coEvery { repository.getDashboard("e1") } returnsMany listOf(
            ApiResult.Error(UiError(ErrorKind.NETWORK)),
            ApiResult.Success(dashboard()),
        )

        val viewModel = DashboardViewModel(repository)
        viewModel.load("e1")
        advanceUntilIdle()
        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)
        assertNull(viewModel.state.value.dashboard)

        viewModel.refresh()
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertEquals("e1", viewModel.state.value.dashboard?.employmentId)
        coVerify(exactly = 2) { repository.getDashboard("e1") }
    }

    private fun dashboard() = EmploymentDashboard(
        employmentId = "e1",
        role = "MANAGER",
        status = "ACTIVE",
        concert = DashboardConcert(
            id = "c1",
            title = "Rock",
            city = "Москва",
            venue = "Kroks",
            startsAt = "2026-05-20T18:30:00Z",
            status = "PUBLISHED",
        ),
        tickets = DashboardCounts(total = 100, done = 40, remaining = 60),
        rider = DashboardRiderSummary(
            exists = true,
            status = "DRAFT",
            itemsTotal = 4,
            itemsPurchased = 2,
            itemsRemaining = 2,
            editable = true,
        ),
    )
}
