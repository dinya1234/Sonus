package sonus.android.feature.guide

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.DashboardRepository
import sonus.android.domain.model.EmploymentGuide
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GuideViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<DashboardRepository>(relaxed = true)

    @Test
    fun `load maps guide for employment`() = runTest {
        coEvery { repository.getGuide("e1") } returns ApiResult.Success(guide())

        val viewModel = GuideViewModel(repository)
        viewModel.load("e1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("g1", state.guide?.id)
        assertEquals("SCAN", state.guide?.role)
        assertEquals("Проверять билеты", state.guide?.content)
        assertNull(state.error)
        assertEquals(false, state.isLoading)
        coVerify(exactly = 1) { repository.getGuide("e1") }
    }

    @Test
    fun `error can be retried with same employment id`() = runTest {
        coEvery { repository.getGuide("e1") } returnsMany listOf(
            ApiResult.Error(UiError(ErrorKind.NOT_FOUND)),
            ApiResult.Success(guide()),
        )

        val viewModel = GuideViewModel(repository)
        viewModel.load("e1")
        advanceUntilIdle()
        assertEquals(ErrorKind.NOT_FOUND, viewModel.state.value.error?.kind)

        viewModel.load("e1")
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertEquals("g1", viewModel.state.value.guide?.id)
        coVerify(exactly = 2) { repository.getGuide("e1") }
    }

    private fun guide() = EmploymentGuide(
        id = "g1",
        role = "SCAN",
        title = "Инструкция сканера",
        content = "Проверять билеты",
        updatedAt = "2026-05-20T19:00:00Z",
    )
}
