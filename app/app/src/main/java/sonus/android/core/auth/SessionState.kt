package sonus.android.core.auth

import sonus.android.domain.model.User

sealed interface SessionState {
    data object Unknown : SessionState
    data object LoggedOut : SessionState
    data object Blocked : SessionState
    data class Authenticated(val user: User) : SessionState
}
