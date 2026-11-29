package gng.android.feature.auth.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import gng.android.R
import gng.android.core.error.ErrorKind
import gng.android.core.error.UiError
import gng.android.core.network.ApiResult
import gng.android.core.ui.UiText
import gng.android.core.util.Validators
import gng.android.data.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RegisterUiState(
    val email: String = "",
    val password: String = "",
    val passwordConfirm: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val passwordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val emailError: UiText? = null,
    val passwordError: UiText? = null,
    val passwordConfirmError: UiText? = null,
    val firstNameError: UiText? = null,
    val lastNameError: UiText? = null,
    val phoneError: UiText? = null,
    val generalError: UiError? = null,
    val isRegistered: Boolean = false,
    val isBlocked: Boolean = false,
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, emailError = null, generalError = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update {
            it.copy(
                password = value,
                passwordError = null,
                passwordConfirmError = null,
                generalError = null,
            )
        }
    }

    fun onPasswordConfirmChange(value: String) {
        _state.update {
            it.copy(passwordConfirm = value, passwordConfirmError = null, generalError = null)
        }
    }

    fun onFirstNameChange(value: String) {
        _state.update { it.copy(firstName = value, firstNameError = null, generalError = null) }
    }

    fun onLastNameChange(value: String) {
        _state.update { it.copy(lastName = value, lastNameError = null, generalError = null) }
    }

    fun onPhoneChange(value: String) {
        _state.update { it.copy(phone = value, phoneError = null, generalError = null) }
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
        val passwordError = when {
            current.password.isBlank() -> UiText.Res(R.string.error_password_required)
            !Validators.isPasswordLengthValid(current.password) ->
                UiText.Res(R.string.error_password_length)
            else -> null
        }
        val passwordConfirmError = if (current.passwordConfirm != current.password) {
            UiText.Res(R.string.error_password_mismatch)
        } else {
            null
        }
        val firstNameError = if (!Validators.isNameValid(current.firstName)) {
            if (current.firstName.isBlank()) {
                UiText.Res(R.string.error_field_required)
            } else {
                UiText.Res(R.string.error_name_too_long)
            }
        } else {
            null
        }
        val lastNameError = if (!Validators.isNameValid(current.lastName)) {
            if (current.lastName.isBlank()) {
                UiText.Res(R.string.error_field_required)
            } else {
                UiText.Res(R.string.error_name_too_long)
            }
        } else {
            null
        }
        val phoneError = if (current.phone.trim().length > MAX_PHONE_LENGTH) {
            UiText.Res(R.string.error_phone_too_long)
        } else {
            null
        }

        if (emailError != null || passwordError != null || passwordConfirmError != null ||
            firstNameError != null || lastNameError != null || phoneError != null
        ) {
            _state.update {
                it.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    passwordConfirmError = passwordConfirmError,
                    firstNameError = firstNameError,
                    lastNameError = lastNameError,
                    phoneError = phoneError,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, generalError = null) }
            val result = authRepository.register(
                email = current.email,
                password = current.password,
                firstName = current.firstName,
                lastName = current.lastName,
                phone = current.phone,
            )
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(isSubmitting = false, isRegistered = true)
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
                                firstNameError = error.fieldErrors["firstName"] ?: it.firstNameError,
                                lastNameError = error.fieldErrors["lastName"] ?: it.lastNameError,
                                phoneError = error.fieldErrors["phone"] ?: it.phoneError,
                            )
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val MAX_PHONE_LENGTH = 30
    }
}
