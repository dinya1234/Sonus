package sonus.android.feature.manager.staff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.StaffMember
import sonus.android.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StaffUiState(
    val staff: List<StaffMember> = emptyList(),
    val query: String = "",
    val searchResults: List<DirectoryUser> = emptyList(),
    val selectedUser: DirectoryUser? = null,
    val selectedRole: String = ConcertRules.ROLE_SCAN,
    val availableRoles: List<String> = ConcertRules.ROLES,
    val isAdmin: Boolean = false,
    val isLoading: Boolean = false,
    val isSearching: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
)

@HiltViewModel
class StaffViewModel @Inject constructor(
    private val repository: ManagerRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(StaffUiState())
    val state: StateFlow<StaffUiState> = _state.asStateFlow()

    private var currentUser: User? = null

    fun load(concertId: String) {
        currentUser = sessionManager.currentUser
        _state.update {
            it.copy(
                isAdmin = currentUser?.isAdmin == true,
                availableRoles = ConcertRules.selectableRoles(currentUser),
                isLoading = true,
                error = null,
            )
        }
        viewModelScope.launch {
            when (val result = repository.getStaff(concertId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(staff = result.data, isLoading = false, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun canEditRole(role: String): Boolean = ConcertRules.canEditManagerRole(currentUser, role)

    fun canRemove(role: String): Boolean = ConcertRules.canRemoveStaff(currentUser, role)

    fun onQueryChange(value: String) {
        _state.update {
            it.copy(
                query = value,
                searchResults = emptyList(),
                selectedUser = null,
                actionError = null,
                message = null,
            )
        }
    }

    fun onRoleSelected(role: String) {
        _state.update { it.copy(selectedRole = role) }
    }

    fun onUserSelected(user: DirectoryUser) {
        _state.update {
            it.copy(selectedUser = user, searchResults = emptyList(), query = user.fullName)
        }
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isSearching = true, actionError = null, message = null) }
            when (val result = repository.searchUsers(query)) {
                is ApiResult.Success -> _state.update {
                    it.copy(searchResults = result.data, isSearching = false)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSearching = false, actionError = result.error)
                }
            }
        }
    }

    fun assign(concertId: String) {
        val user = _state.value.selectedUser ?: return
        val role = _state.value.selectedRole
        if (_state.value.isSaving) return
        if (!ConcertRules.canEditManagerRole(currentUser, role)) {
            _state.update { it.copy(actionError = UiError(ErrorKind.FORBIDDEN)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.assignStaff(concertId, user.id, role)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        staff = current.staff.filterNot { it.id == result.data.id } + result.data,
                        selectedUser = null,
                        query = "",
                        searchResults = emptyList(),
                        isSaving = false,
                        message = UiText.Res(R.string.manager_saved),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun changeRole(concertId: String, employmentId: String, role: String) {
        if (_state.value.isSaving) return
        val currentRole = _state.value.staff.firstOrNull { it.id == employmentId }?.role
        if (currentRole == null ||
            !ConcertRules.canChangeStaffRole(currentUser, currentRole, role)
        ) {
            _state.update { it.copy(actionError = UiError(ErrorKind.FORBIDDEN)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.updateStaffRole(concertId, employmentId, role)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        staff = current.staff.map {
                            if (it.id == result.data.id) result.data else it
                        },
                        isSaving = false,
                        message = UiText.Res(R.string.manager_saved),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun remove(concertId: String, employmentId: String) {
        if (_state.value.isSaving) return
        val role = _state.value.staff.firstOrNull { it.id == employmentId }?.role
        if (role == null || !ConcertRules.canRemoveStaff(currentUser, role)) {
            _state.update { it.copy(actionError = UiError(ErrorKind.FORBIDDEN)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.removeStaff(concertId, employmentId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        staff = current.staff.filterNot { it.id == employmentId },
                        isSaving = false,
                        message = UiText.Res(R.string.manager_deleted),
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
}
