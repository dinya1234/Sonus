package sonus.android.core.auth

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.data.remote.AuthApi
import sonus.android.data.remote.dto.RefreshTokenRequestDto
import sonus.android.data.remote.toDomain
import sonus.android.domain.model.AuthTokens
import sonus.android.domain.model.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionManager @Inject constructor(
    private val tokenStore: TokenStore,
    private val authApi: AuthApi,
    private val errorMapper: ErrorMapper,
) {

    private val refreshMutex = Mutex()

    private val _state = MutableStateFlow<SessionState>(SessionState.Unknown)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    val currentUser: User?
        get() = (_state.value as? SessionState.Authenticated)?.user

    fun accessToken(): String? = tokenStore.accessToken

    fun onAuthenticated(user: User, tokens: AuthTokens) {
        tokenStore.save(tokens)
        _state.value = SessionState.Authenticated(user)
    }

    fun onUserLoaded(user: User) {
        _state.value = SessionState.Authenticated(user)
    }

    fun clearSession() {
        tokenStore.clear()
        _state.value = SessionState.LoggedOut
    }

    fun markBlocked() {
        tokenStore.clear()
        _state.value = SessionState.Blocked
    }

    suspend fun refreshAccessToken(failedAccessToken: String?): String? = refreshMutex.withLock {
        val refreshToken = tokenStore.refreshToken
        if (refreshToken.isNullOrBlank()) {
            clearSession()
            return@withLock null
        }

        val currentAccessToken = tokenStore.accessToken
        if (failedAccessToken != null &&
            !currentAccessToken.isNullOrBlank() &&
            currentAccessToken != failedAccessToken
        ) {
            return@withLock currentAccessToken
        }

        try {
            val response = authApi.refresh(RefreshTokenRequestDto(refreshToken))
            tokenStore.save(AuthTokens(response.accessToken, response.refreshToken))
            _state.value = SessionState.Authenticated(response.user.toDomain())
            response.accessToken
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = errorMapper.map(e)
            if (error.kind == ErrorKind.BLOCKED) {
                markBlocked()
            } else {
                clearSession()
            }
            null
        }
    }
}
