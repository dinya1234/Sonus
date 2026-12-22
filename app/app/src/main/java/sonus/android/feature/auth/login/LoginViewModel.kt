package sonus.android.feature.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sonus.android.R
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.core.util.Validators
import sonus.android.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val generalError: UiError? = null,
    val isLoggedIn: Boolean = false,
    val isBlocked: Boolean = false,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, emailError = null, generalError = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, passwordError = null, generalError = null) }
    }

    fun togglePasswordVisibility() {
        _state.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun submit() {
        val current = _state.value
        if (current.isSubmitting) return

        val emailError = if (!Validators.isValidEmail(current.email)) {
            UiText.Res(R.string.error_email_invalid)
        } else {
            null
        }
        val passwordError = validatePassword(current.password)
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, generalError = null) }
            when (val result = authRepository.login(current.email, current.password)) {
                is ApiResult.Success -> _state.update {
                    it.copy(isSubmitting = false, isLoggedIn = true)
                }

                is ApiResult.Error -> {
                    val error = result.error
                    if (error.kind == ErrorKind.BLOCKED) {
                        _state.update { it.copy(isSubmitting = false, isBlocked = true) }
                    } else {
                        _state.update {
                            it.copy(
                                isSubmitting = false,
                                generalError = error,
                                emailError = error.fieldErrors["email"] ?: it.emailError,
                                passwordError = error.fieldErrors["password"] ?: it.passwordError,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun validatePassword(password: String): UiText? = when {
        password.isBlank() -> UiText.Res(R.string.error_password_required)
        !Validators.isPasswordLengthValid(password) -> UiText.Res(R.string.error_password_length)
        else -> null
    }
}
