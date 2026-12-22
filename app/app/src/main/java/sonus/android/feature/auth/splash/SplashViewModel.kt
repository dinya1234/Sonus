package sonus.android.feature.auth.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sonus.android.core.auth.SessionState
import sonus.android.data.repository.AuthRepository
import sonus.android.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SplashUiState {
    data object Loading : SplashUiState
    data class Navigate(val destination: String) : SplashUiState
}

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<SplashUiState>(SplashUiState.Loading)
    val state: StateFlow<SplashUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val destination = when (authRepository.restoreSession()) {
                is SessionState.Authenticated -> Routes.HOME
                SessionState.Blocked -> Routes.BLOCKED
                else -> Routes.LOGIN
            }
            _state.value = SplashUiState.Navigate(destination)
        }
    }
}
