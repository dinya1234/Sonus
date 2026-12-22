package sonus.android.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.AvatarUrlResolver
import sonus.android.core.ui.UiText
import sonus.android.core.util.Validators
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.model.Employment
import sonus.android.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: User? = null,
    val avatarUrl: String? = null,
    val employments: List<Employment> = emptyList(),
    val isLoading: Boolean = false,
    val error: UiError? = null,
    val firstName: String = "",
    val lastName: String = "",
    val phone: String = "",
    val firstNameError: UiText? = null,
    val lastNameError: UiText? = null,
    val phoneError: UiText? = null,
    val saveError: UiError? = null,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val avatarError: UiError? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val avatarUrlResolver = AvatarUrlResolver()
    private var avatarVersion: Long = 0L

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private var screenShownOnce = false

    init {
        val cached = sessionManager.currentUser
        if (cached != null) {
            _state.update { applyProfile(it, cached) }
        }
        load()
    }

    fun onScreenShown() {
        if (!screenShownOnce) {
            screenShownOnce = true
            return
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val profileResult = repository.getProfile()
            val employmentsResult = repository.getEmployments()

            _state.update { current ->
                var next = current.copy(
                    isLoading = false,
                    error = null,
                )
                when (profileResult) {
                    is ApiResult.Success -> {
                        if (avatarVersion == 0L && !profileResult.data.avatarUrl.isNullOrBlank()) {
                            avatarVersion = System.currentTimeMillis()
                        }
                        next = applyProfile(next, profileResult.data)
                    }
                    is ApiResult.Error -> next = next.copy(error = profileResult.error)
                }
                when (employmentsResult) {
                    is ApiResult.Success -> next = next.copy(employments = employmentsResult.data)
                    is ApiResult.Error -> if (next.error == null) {
                        next = next.copy(error = employmentsResult.error)
                    }
                }
                next
            }
        }
    }

    fun onFirstNameChange(value: String) {
        _state.update { it.copy(firstName = value, firstNameError = null, saveError = null) }
    }

    fun onLastNameChange(value: String) {
        _state.update { it.copy(lastName = value, lastNameError = null, saveError = null) }
    }

    fun onPhoneChange(value: String) {
        _state.update { it.copy(phone = value, phoneError = null, saveError = null) }
    }

    fun consumeSaved() {
        _state.update { it.copy(saved = false) }
    }

    fun save() {
        val current = _state.value
        if (current.isSaving) return

        val firstNameError = nameError(current.firstName)
        val lastNameError = nameError(current.lastName)
        val phoneError = if (current.phone.trim().length > MAX_PHONE_LENGTH) {
            UiText.Res(R.string.error_phone_too_long)
        } else {
            null
        }
        if (firstNameError != null || lastNameError != null || phoneError != null) {
            _state.update {
                it.copy(
                    firstNameError = firstNameError,
                    lastNameError = lastNameError,
                    phoneError = phoneError,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, saveError = null) }
            when (val result = repository.updateProfile(
                firstName = current.firstName,
                lastName = current.lastName,
                phone = current.phone,
                avatarUrl = current.profile?.avatarUrl,
            )) {
                is ApiResult.Success -> _state.update {
                    applyProfile(it.copy(isSaving = false, saved = true), result.data)
                }

                is ApiResult.Error -> {
                    val error = result.error
                    if (error.kind == ErrorKind.BLOCKED) return@launch
                    _state.update {
                        it.copy(
                            isSaving = false,
                            saveError = error,
                            firstNameError = error.fieldErrors["firstName"] ?: it.firstNameError,
                            lastNameError = error.fieldErrors["lastName"] ?: it.lastNameError,
                            phoneError = error.fieldErrors["phone"] ?: it.phoneError,
                        )
                    }
                }
            }
        }
    }

    fun uploadAvatar(uri: String) {
        if (_state.value.isUploadingAvatar) return
        viewModelScope.launch {
            _state.update { it.copy(isUploadingAvatar = true, avatarError = null) }
            when (val result = repository.uploadAvatar(uri)) {
                is ApiResult.Success -> _state.update {
                    avatarVersion = System.currentTimeMillis()
                    applyAvatar(it.copy(isUploadingAvatar = false), result.data)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isUploadingAvatar = false, avatarError = result.error)
                }
            }
        }
    }

    fun deleteAvatar() {
        if (_state.value.isUploadingAvatar) return
        viewModelScope.launch {
            _state.update { it.copy(isUploadingAvatar = true, avatarError = null) }
            when (val result = repository.deleteAvatar()) {
                is ApiResult.Success -> _state.update {
                    avatarVersion = System.currentTimeMillis()
                    applyAvatar(it.copy(isUploadingAvatar = false), result.data)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isUploadingAvatar = false, avatarError = result.error)
                }
            }
        }
    }

    private fun applyProfile(current: ProfileUiState, user: User): ProfileUiState = current.copy(
        profile = user,
        avatarUrl = resolvedAvatarUrl(user.avatarUrl),
        firstName = user.firstName,
        lastName = user.lastName,
        phone = user.phone.orEmpty(),
    )

    private fun applyAvatar(current: ProfileUiState, user: User): ProfileUiState = current.copy(
        profile = user,
        avatarUrl = resolvedAvatarUrl(user.avatarUrl),
    )

    private fun resolvedAvatarUrl(raw: String?): String? {
        val resolved = avatarUrlResolver.resolve(raw) ?: return null
        val separator = if (resolved.contains('?')) '&' else '?'
        return if (avatarVersion == 0L) resolved else "$resolved${separator}v=$avatarVersion"
    }

    private fun nameError(value: String): UiText? = when {
        value.isBlank() -> UiText.Res(R.string.error_field_required)
        !Validators.isNameValid(value) -> UiText.Res(R.string.error_name_too_long)
        else -> null
    }

    private companion object {
        const val MAX_PHONE_LENGTH = 30
    }
}
