package gng.android.feature.admin.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gng.android.R
import gng.android.core.auth.SessionManager
import gng.android.core.error.ErrorKind
import gng.android.core.error.UiError
import gng.android.core.network.ApiResult
import gng.android.core.ui.UiText
import gng.android.data.repository.AdminRepository
import gng.android.domain.model.User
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

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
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
