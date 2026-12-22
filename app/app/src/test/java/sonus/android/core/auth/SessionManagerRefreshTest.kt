package sonus.android.core.auth

import sonus.android.core.error.ErrorMapper
import sonus.android.data.remote.AuthApi
import sonus.android.data.remote.dto.AuthResponseDto
import sonus.android.data.remote.dto.LoginRequestDto
import sonus.android.data.remote.dto.RefreshTokenRequestDto
import sonus.android.data.remote.dto.RegisterRequestDto
import sonus.android.data.remote.dto.UserResponseDto
import sonus.android.domain.model.AuthTokens
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class SessionManagerRefreshTest {

    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })
    private lateinit var tokenStore: InMemoryTokenStore
    private lateinit var authApi: FakeAuthApi
    private lateinit var sessionManager: SessionManager

    @Before
    fun setUp() {
        tokenStore = InMemoryTokenStore(access = "old-access", refresh = "old-refresh")
        authApi = FakeAuthApi()
        sessionManager = SessionManager(tokenStore, authApi, errorMapper)
    }

    @Test
    fun `concurrent refresh performs a single network call`() = runTest {
        authApi.onRefresh = {
            delay(50)
            authResponse(access = "new-access", refresh = "new-refresh")
        }

        val results = (1..10)
            .map { async { sessionManager.refreshAccessToken("old-access") } }
            .awaitAll()

        assertEquals(1, authApi.refreshCalls)
        assertTrue(results.all { it == "new-access" })
        assertEquals("new-access", tokenStore.accessToken)
        assertEquals("new-refresh", tokenStore.refreshToken)
        assertTrue(sessionManager.state.value is SessionState.Authenticated)
    }

    @Test
    fun `already refreshed token is returned without network call`() = runTest {
        tokenStore.save(AuthTokens(accessToken = "new-access", refreshToken = "new-refresh"))

        val result = sessionManager.refreshAccessToken("old-access")

        assertEquals("new-access", result)
        assertEquals(0, authApi.refreshCalls)
    }

    @Test
    fun `missing refresh token logs out without network call`() = runTest {
        tokenStore.clear()

        val result = sessionManager.refreshAccessToken("old-access")

        assertNull(result)
        assertEquals(0, authApi.refreshCalls)
        assertEquals(SessionState.LoggedOut, sessionManager.state.value)
    }

    @Test
    fun `revoked refresh token clears session`() = runTest {
        authApi.onRefresh = {
            throw httpException(
                status = 401,
                body = """{"status":401,"detail":"Invalid token","code":"INVALID_TOKEN"}""",
            )
        }

        val result = sessionManager.refreshAccessToken("old-access")

        assertNull(result)
        assertEquals(1, authApi.refreshCalls)
        assertEquals(SessionState.LoggedOut, sessionManager.state.value)
        assertNull(tokenStore.accessToken)
        assertNull(tokenStore.refreshToken)
    }

    @Test
    fun `user blocked response marks session blocked`() = runTest {
        authApi.onRefresh = {
            throw httpException(
                status = 403,
                body = """{"status":403,"detail":"User is blocked","code":"USER_BLOCKED"}""",
            )
        }

        val result = sessionManager.refreshAccessToken("old-access")

        assertNull(result)
        assertEquals(SessionState.Blocked, sessionManager.state.value)
        assertNull(tokenStore.refreshToken)
    }

    @Test
    fun `network failure clears session`() = runTest {
        authApi.onRefresh = { throw java.io.IOException("no connection") }

        val result = sessionManager.refreshAccessToken("old-access")

        assertNull(result)
        assertEquals(SessionState.LoggedOut, sessionManager.state.value)
    }

    private fun authResponse(access: String, refresh: String): AuthResponseDto =
        AuthResponseDto(
            accessToken = access,
            refreshToken = refresh,
            tokenType = "Bearer",
            expiresIn = 1800,
            user = UserResponseDto(
                id = "3fa85f64-5717-4562-b3fc-2c963f66afa6",
                email = "ivan@example.com",
                firstName = "Иван",
                lastName = "Петров",
                isManager = false,
                isAdmin = false,
                isBlocked = false,
            ),
        )

    private fun httpException(status: Int, body: String): HttpException =
        HttpException(
            Response.error<Unit>(
                status,
                body.toResponseBody("application/problem+json".toMediaType()),
            ),
        )

    private class InMemoryTokenStore(
        access: String? = null,
        refresh: String? = null,
    ) : TokenStore {

        override var accessToken: String? = access
            private set

        override var refreshToken: String? = refresh
            private set

        override fun save(tokens: AuthTokens) {
            accessToken = tokens.accessToken
            refreshToken = tokens.refreshToken
        }

        override fun clear() {
            accessToken = null
            refreshToken = null
        }
    }

    private class FakeAuthApi : AuthApi {

        var refreshCalls: Int = 0
        var onRefresh: suspend (RefreshTokenRequestDto) -> AuthResponseDto = {
            error("refresh handler is not configured")
        }

        override suspend fun register(body: RegisterRequestDto): AuthResponseDto =
            error("not used in tests")

        override suspend fun login(body: LoginRequestDto): AuthResponseDto =
            error("not used in tests")

        override suspend fun refresh(body: RefreshTokenRequestDto): AuthResponseDto {
            refreshCalls++
            return onRefresh(body)
        }
    }
}
