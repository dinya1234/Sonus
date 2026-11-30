package gng.android.data.repository

import gng.android.core.auth.SessionManager
import gng.android.core.auth.SessionState
import gng.android.core.auth.TokenStore
import gng.android.core.error.ErrorKind
import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.AuthApi
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.AuthResponseDto
import gng.android.data.remote.dto.LoginRequestDto
import gng.android.data.remote.dto.RefreshTokenRequestDto
import gng.android.data.remote.dto.RegisterRequestDto
import gng.android.data.remote.toDomain
import gng.android.data.remote.toTokens
import gng.android.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val api: GngApi,
    private val tokenStore: TokenStore,
    private val sessionManager: SessionManager,
    private val errorMapper: ErrorMapper,
    private val deviceTokenRepository: DeviceTokenRepository,
) {

    suspend fun restoreSession(): SessionState {
        if (tokenStore.accessToken.isNullOrBlank() || tokenStore.refreshToken.isNullOrBlank()) {
            sessionManager.clearSession()
            return SessionState.LoggedOut
        }

        return when (val result = safeApiCall(errorMapper) { api.getMe() }) {
            is ApiResult.Success -> {
                val user = result.data.toDomain()
                sessionManager.onUserLoaded(user)
                deviceTokenRepository.registerCurrentToken()
                SessionState.Authenticated(user)
            }

            is ApiResult.Error -> {
                if (result.error.kind == ErrorKind.BLOCKED) {
                    sessionManager.markBlocked()
                } else {
                    sessionManager.clearSession()
                }
                sessionManager.state.value
            }
        }
    }

    suspend fun login(email: String, password: String): ApiResult<User> =
        authCall { authApi.login(LoginRequestDto(email = email.trim(), password = password)) }

    suspend fun register(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phone: String?,
    ): ApiResult<User> = authCall {
        authApi.register(
            RegisterRequestDto(
                email = email.trim(),
                password = password,
                firstName = firstName.trim(),
                lastName = lastName.trim(),
                phone = phone?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    suspend fun logout() {
        val refreshToken = tokenStore.refreshToken
        if (!refreshToken.isNullOrBlank()) {
            runCatching { api.logout(RefreshTokenRequestDto(refreshToken)) }
        }
        deviceTokenRepository.unregisterCurrentToken()
        sessionManager.clearSession()
    }

    private suspend fun authCall(call: suspend () -> AuthResponseDto): ApiResult<User> =
        when (val result = safeApiCall(errorMapper, call)) {
            is ApiResult.Success -> {
                val response = result.data
                val user = response.user.toDomain()
                sessionManager.onAuthenticated(user, response.toTokens())
                                deviceTokenRepository.registerCurrentToken()
                ApiResult.Success(user)
            }

            is ApiResult.Error -> {
                if (result.error.kind == ErrorKind.BLOCKED) {
                    sessionManager.markBlocked()
                }
                result
            }
        }
}
