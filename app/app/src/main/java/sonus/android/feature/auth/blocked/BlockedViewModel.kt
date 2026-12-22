package sonus.android.feature.auth.blocked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sonus.android.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BlockedViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _loggedOut = MutableStateFlow(false)
    val loggedOut: StateFlow<Boolean> = _loggedOut.asStateFlow()

    fun logout() {
        if (_loggedOut.value) return
        viewModelScope.launch {
            authRepository.logout()
            _loggedOut.value = true
        }
    }
}
