package sonus.android.feature.profile

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.model.Employment
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load fills profile employments and avatar url`() = runTest {
        every { sessionManager.currentUser } returns null
        coEvery { repository.getProfile() } returns ApiResult.Success(user())
        coEvery { repository.getEmployments() } returns ApiResult.Success(listOf(employment()))

        val viewModel = ProfileViewModel(repository, sessionManager)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("u1", state.profile?.id)
        assertEquals("Иван", state.firstName)
        assertEquals("123", state.phone)
        assertTrue(
            state.avatarUrl?.startsWith("http://10.0.2.2:8080/api/v1/users/u1/avatar?") == true,
        )
        assertTrue(state.avatarUrl?.contains("v=") == true)
        assertEquals(listOf("e1"), state.employments.map { it.id })
    }

    @Test
    fun `invalid form blocks network call`() = runTest {
        stubSuccessfulLoad()

        val viewModel = ProfileViewModel(repository, sessionManager)
        advanceUntilIdle()
        viewModel.onFirstNameChange("")
        viewModel.save()
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.firstNameError)
        coVerify(exactly = 0) {
            repository.updateProfile(any(), any(), any(), any())
        }
    }

    @Test
    fun `save updates session and shows success`() = runTest {
        stubSuccessfulLoad()
        val updated = user().copy(firstName = "Пётр")
        coEvery { repository.updateProfile(any(), any(), any(), any()) } returns
            ApiResult.Success(updated)

        val viewModel = ProfileViewModel(repository, sessionManager)
        advanceUntilIdle()
        viewModel.save()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.saved)
        assertEquals("Пётр", state.profile?.firstName)
        assertEquals("Пётр", state.firstName)
        coVerify(exactly = 1) {
            repository.updateProfile("Иван", "Иванов", "123", "/api/v1/users/u1/avatar")
        }
    }

    @Test
    fun `load error is displayed`() = runTest {
        every { sessionManager.currentUser } returns null
        coEvery { repository.getProfile() } returns
            ApiResult.Error(UiError(ErrorKind.NETWORK))
        coEvery { repository.getEmployments() } returns ApiResult.Success(emptyList())

        val viewModel = ProfileViewModel(repository, sessionManager)
        advanceUntilIdle()

        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)
    }

    private fun stubSuccessfulLoad() {
        every { sessionManager.currentUser } returns user()
        coEvery { repository.getProfile() } returns ApiResult.Success(user())
        coEvery { repository.getEmployments() } returns ApiResult.Success(listOf(employment()))
    }

    private fun user() = User(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        phone = "123",
        avatarUrl = "/api/v1/users/u1/avatar",
    )

    private fun employment() = Employment(
        id = "e1",
        concertId = "c1",
        concertTitle = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        role = "SCAN",
        status = "ACTIVE",
    )
}
