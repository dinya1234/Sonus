package sonus.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sonus.android.core.auth.SessionManager
import sonus.android.core.auth.SessionState
import sonus.android.data.repository.AuthRepository
import sonus.android.domain.model.User
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val user: User? = null,
    val showLogoutDialog: Boolean = false,
    val isLoggingOut: Boolean = false,
    val isLoggedOut: Boolean = false,
    val isBlocked: Boolean = false,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(user = sessionManager.currentUser))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            sessionManager.state.collect { session ->
                when (session) {
                    is SessionState.Authenticated -> _state.update { it.copy(user = session.user) }
                    SessionState.Blocked -> _state.update { it.copy(isBlocked = true) }
                    SessionState.LoggedOut -> if (_state.value.user != null) {
                        _state.update { it.copy(isLoggedOut = true) }
                    }
                    SessionState.Unknown -> Unit
                }
            }
        }

                        if (sessionManager.currentUser == null) {
            viewModelScope.launch {
                when (authRepository.restoreSession()) {
                    is SessionState.Authenticated -> Unit
                    SessionState.Blocked -> _state.update { it.copy(isBlocked = true) }
                    else -> _state.update { it.copy(isLoggedOut = true) }
                }
            }
        }
    }

    fun showLogoutDialog() {
        _state.update { it.copy(showLogoutDialog = true) }
    }

    fun dismissLogoutDialog() {
        _state.update { it.copy(showLogoutDialog = false) }
    }

    fun logout() {
        if (_state.value.isLoggingOut) return
        viewModelScope.launch {
            _state.update { it.copy(isLoggingOut = true, showLogoutDialog = false) }
            authRepository.logout()
            _state.update { it.copy(isLoggingOut = false, isLoggedOut = true) }
        }
    }
}
