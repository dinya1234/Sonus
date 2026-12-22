package sonus.android.data.repository

import sonus.android.core.auth.SessionManager
import sonus.android.core.auth.SessionState
import sonus.android.core.auth.TokenStore
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.AuthApi
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.AuthResponseDto
import sonus.android.data.remote.dto.LoginRequestDto
import sonus.android.data.remote.dto.RefreshTokenRequestDto
import sonus.android.data.remote.dto.RegisterRequestDto
import sonus.android.data.remote.toDomain
import sonus.android.data.remote.toTokens
import sonus.android.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val api: SonusApi,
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
