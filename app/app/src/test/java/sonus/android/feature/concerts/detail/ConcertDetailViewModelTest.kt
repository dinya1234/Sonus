package sonus.android.feature.concerts.detail

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.model.Concert
import sonus.android.domain.model.Employment
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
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
class ConcertDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val concerts = mockk<ConcertRepository>(relaxed = true)
    private val profile = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    init {
        every { sessionManager.currentUser } returns null
    }

    @Test
    fun `shows role from active employment for this concert`() = runTest {
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert())
        coEvery { profile.getEmployments() } returns ApiResult.Success(
            listOf(
                employment("e1", "c1", "SCAN", "ACTIVE"),
                employment("e2", "c1", "MERCH", "CANCELLED"),
                employment("e3", "c2", "PHOTOGRAPHER", "ACTIVE"),
            ),
        )

        val viewModel = ConcertDetailViewModel(concerts, profile, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("c1", state.concert?.id)
        assertEquals("SCAN", state.myRole)
        assertEquals("e1", state.myEmploymentId)
        assertEquals("ACTIVE", state.myEmploymentStatus)
        assertTrue(state.canScan)
        assertFalse(state.canMerch)
        assertNull(state.error)
    }

    @Test
    fun `employment failure does not hide concert`() = runTest {
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert())
        coEvery { profile.getEmployments() } returns
            ApiResult.Error(UiError(ErrorKind.NETWORK))

        val viewModel = ConcertDetailViewModel(concerts, profile, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals("c1", viewModel.state.value.concert?.id)
        assertNull(viewModel.state.value.myRole)
        assertNull(viewModel.state.value.myEmploymentId)
    }

    @Test
    fun `concert error shown with retry available`() = runTest {
        coEvery { concerts.getConcert("c1") } returns
            ApiResult.Error(UiError(ErrorKind.NOT_FOUND))

        val viewModel = ConcertDetailViewModel(concerts, profile, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.concert)
        assertEquals(ErrorKind.NOT_FOUND, state.error?.kind)
        assertEquals(true, state.canRetry)
    }

    @Test
    fun `platform manager sees manage action`() = runTest {
        every { sessionManager.currentUser } returns user().copy(isManager = true)
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert())
        coEvery { profile.getEmployments() } returns ApiResult.Success(emptyList())

        val viewModel = ConcertDetailViewModel(concerts, profile, sessionManager)
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canManage)
        assertTrue(viewModel.state.value.canScan)
        assertTrue(viewModel.state.value.canMerch)
    }

    private fun user() = User(
        id = "u1",
        email = "manager@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isManager = true,
    )

    private fun concert() = Concert(
        id = "c1",
        title = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "PUBLISHED",
    )

    private fun employment(
        id: String,
        concertId: String,
        role: String,
        status: String,
    ) = Employment(
        id = id,
        concertId = concertId,
        concertTitle = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        role = role,
        status = status,
    )
}
