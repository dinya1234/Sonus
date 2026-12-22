package sonus.android.data.repository

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.UpdateProfileRequestDto
import sonus.android.data.remote.dto.UserResponseDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `full replace keeps external avatar and phone`() = runTest {
        coEvery { api.updateMe(any()) } returns user()

        val result = repository().updateProfile(
            firstName = "Иван",
            lastName = "Иванов",
            phone = "123",
            avatarUrl = "https://cdn.example.com/avatar.png",
        )

        assertTrue(result is ApiResult.Success)
        val body = slot<UpdateProfileRequestDto>()
        coVerify(exactly = 1) { api.updateMe(capture(body)) }
        assertEquals("Иван", body.captured.firstName)
        assertEquals("Иванов", body.captured.lastName)
        assertEquals("123", body.captured.phone)
        assertEquals("https://cdn.example.com/avatar.png", body.captured.avatarUrl)
    }

    @Test
    fun `empty phone and uploaded file path are cleared`() = runTest {
        coEvery { api.updateMe(any()) } returns user()

        repository().updateProfile(
            firstName = "Иван",
            lastName = "Иванов",
            phone = "",
            avatarUrl = "/api/v1/users/u1/avatar",
        )

        val body = slot<UpdateProfileRequestDto>()
        coVerify(exactly = 1) { api.updateMe(capture(body)) }
        assertNull(body.captured.phone)
        assertNull(body.captured.avatarUrl)
    }

    private fun repository() = ProfileRepositoryImpl(
        api = api,
        sessionManager = sessionManager,
        errorMapper = errorMapper,
        fileReader = mockk(relaxed = true),
    )

    private fun user() = UserResponseDto(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        avatarUrl = "/api/v1/users/u1/avatar",
    )
}
