package sonus.android.feature.admin.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminUsersUiState(
    val users: List<User> = emptyList(),
    val visibleUsers: List<User> = emptyList(),
    val query: String = "",
    val currentUserId: String? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
    val pendingBlockUser: User? = null,
    val pendingDeleteUser: User? = null,
    val showCreateDialog: Boolean = false,
    val isCreating: Boolean = false,
    val createEmail: String = "",
    val createPassword: String = "",
    val createFirstName: String = "",
    val createLastName: String = "",
    val createPhone: String = "",
    val createManager: Boolean = false,
    val createError: UiError? = null,
)

@HiltViewModel
class AdminUsersViewModel @Inject constructor(
    private val repository: AdminRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AdminUsersUiState(currentUserId = sessionManager.currentUser?.id),
    )
    val state: StateFlow<AdminUsersUiState> = _state.asStateFlow()

    init {
        load(isRefresh = false)
    }

    fun refresh() = load(isRefresh = true)

    fun retry() = load(isRefresh = _state.value.users.isNotEmpty())

    fun onQueryChange(value: String) {
        _state.update { current ->
            current.copy(query = value, visibleUsers = filter(current.users, value))
        }
    }

    fun setManager(userId: String, value: Boolean) {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update {
                it.copy(isSaving = true, actionError = null, message = null)
            }
            when (val result = repository.setManager(userId, value)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        users = replace(current.users, result.data),
                        visibleUsers = replace(current.visibleUsers, result.data),
                        isSaving = false,
                        message = UiText.Res(R.string.admin_user_manager_updated),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun requestBlockToggle(user: User) {
        if (_state.value.isSaving) return
        _state.update { it.copy(pendingBlockUser = user, actionError = null, message = null) }
    }

    fun dismissBlockDialog() {
        _state.update { it.copy(pendingBlockUser = null) }
    }

    fun confirmBlockToggle() {
        val user = _state.value.pendingBlockUser ?: return
        _state.update { it.copy(pendingBlockUser = null) }
        if (user.id == _state.value.currentUserId) {
            _state.update {
                it.copy(
                    actionError = UiError(
                        kind = ErrorKind.FORBIDDEN,
                        message = UiText.Res(R.string.admin_self_block_denied),
                    ),
                )
            }
            return
        }
        setBlocked(user.id, !user.isBlocked)
    }

    fun requestDelete(user: User) {
        if (_state.value.isSaving) return
        _state.update { it.copy(pendingDeleteUser = user, actionError = null, message = null) }
    }

    fun dismissDeleteDialog() {
        _state.update { it.copy(pendingDeleteUser = null) }
    }

    fun confirmDelete() {
        val user = _state.value.pendingDeleteUser ?: return
        _state.update { it.copy(pendingDeleteUser = null) }
        if (user.id == _state.value.currentUserId) {
            _state.update {
                it.copy(
                    actionError = UiError(
                        kind = ErrorKind.FORBIDDEN,
                        message = UiText.Res(R.string.admin_self_delete_denied),
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.deleteUser(user.id)) {
                is ApiResult.Success -> _state.update { current ->
                    val users = current.users.filterNot { it.id == user.id }
                    current.copy(
                        users = users,
                        visibleUsers = filter(users, current.query),
                        isSaving = false,
                        message = UiText.Res(R.string.admin_user_deleted),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun showCreateDialog() {
        _state.update {
            it.copy(
                showCreateDialog = true,
                createEmail = "",
                createPassword = "",
                createFirstName = "",
                createLastName = "",
                createPhone = "",
                createManager = false,
                createError = null,
            )
        }
    }

    fun dismissCreateDialog() {
        _state.update { it.copy(showCreateDialog = false, isCreating = false, createError = null) }
    }

    fun onCreateEmailChange(value: String) = _state.update { it.copy(createEmail = value, createError = null) }
    fun onCreatePasswordChange(value: String) = _state.update { it.copy(createPassword = value, createError = null) }
    fun onCreateFirstNameChange(value: String) = _state.update { it.copy(createFirstName = value, createError = null) }
    fun onCreateLastNameChange(value: String) = _state.update { it.copy(createLastName = value, createError = null) }
    fun onCreatePhoneChange(value: String) = _state.update { it.copy(createPhone = value, createError = null) }
    fun onCreateManagerChange(value: Boolean) = _state.update { it.copy(createManager = value, createError = null) }

    fun createUser() {
        val s = _state.value
        if (s.isCreating) return
        val email = s.createEmail.trim()
        val password = s.createPassword
        val firstName = s.createFirstName.trim()
        val lastName = s.createLastName.trim()
        if (email.isBlank() || password.isBlank() || firstName.isBlank() || lastName.isBlank()) {
            _state.update {
                it.copy(
                    createError = UiError(
                        ErrorKind.VALIDATION,
                        message = UiText.Res(R.string.admin_user_create_validation),
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isCreating = true, createError = null) }
            when (val result = repository.createUser(
                email = email,
                password = password,
                firstName = firstName,
                lastName = lastName,
                phone = s.createPhone.trim().takeIf { it.isNotBlank() },
                manager = s.createManager,
            )) {
                is ApiResult.Success -> _state.update { current ->
                    val users = (current.users + result.data)
                        .distinctBy { it.id }
                        .sortedBy { it.fullName.lowercase() }
                    current.copy(
                        users = users,
                        visibleUsers = filter(users, current.query),
                        isCreating = false,
                        showCreateDialog = false,
                        message = UiText.Res(R.string.admin_user_created),
                        createEmail = "",
                        createPassword = "",
                        createFirstName = "",
                        createLastName = "",
                        createPhone = "",
                        createManager = false,
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isCreating = false, createError = result.error)
                }
            }
        }
    }

    private fun setBlocked(userId: String, value: Boolean) {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update {
                it.copy(isSaving = true, actionError = null, message = null)
            }
            when (val result = repository.setBlocked(userId, value)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        users = replace(current.users, result.data),
                        visibleUsers = replace(current.visibleUsers, result.data),
                        isSaving = false,
                        message = UiText.Res(R.string.admin_user_block_updated),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    private fun load(isRefresh: Boolean) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = !isRefresh,
                    isRefreshing = isRefresh,
                    error = null,
                    currentUserId = sessionManager.currentUser?.id,
                )
            }
            when (val result = repository.getUsers()) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        users = result.data,
                        visibleUsers = filter(result.data, current.query),
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, isRefreshing = false, error = result.error)
                }
            }
        }
    }

    private fun filter(users: List<User>, query: String): List<User> {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return users
        return users.filter { user ->
            user.fullName.lowercase().contains(needle) ||
                user.email.lowercase().contains(needle)
        }
    }

    private fun replace(users: List<User>, updated: User): List<User> =
        users.map { if (it.id == updated.id) updated else it }
}
