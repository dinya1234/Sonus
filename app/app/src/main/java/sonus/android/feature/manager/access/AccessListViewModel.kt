package sonus.android.feature.manager.access

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.AccessEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccessListUiState(
    val entries: List<AccessEntry> = emptyList(),
    val fullName: String = "",
    val phone: String = "",
    val note: String = "",
    val editingId: String? = null,
    val fullNameError: UiText? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
)

@HiltViewModel
class AccessListViewModel @Inject constructor(
    private val repository: ManagerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AccessListUiState())
    val state: StateFlow<AccessListUiState> = _state.asStateFlow()

    fun load(concertId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = repository.getAccessList(concertId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(entries = result.data, isLoading = false, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun onFullNameChange(value: String) {
        _state.update { it.copy(fullName = value, fullNameError = null, actionError = null) }
    }

    fun onPhoneChange(value: String) {
        _state.update { it.copy(phone = value, actionError = null) }
    }

    fun onNoteChange(value: String) {
        _state.update { it.copy(note = value, actionError = null) }
    }

    fun startEdit(entry: AccessEntry) {
        _state.update {
            it.copy(
                editingId = entry.id,
                fullName = entry.fullName,
                phone = entry.phone.orEmpty(),
                note = entry.note.orEmpty(),
                fullNameError = null,
                actionError = null,
            )
        }
    }

    fun clearForm() {
        _state.update {
            it.copy(
                editingId = null,
                fullName = "",
                phone = "",
                note = "",
                fullNameError = null,
            )
        }
    }

    fun save(concertId: String) {
        val current = _state.value
        if (current.isSaving) return
        val nameError = if (current.fullName.isBlank()) {
            UiText.Res(R.string.error_field_required)
        } else {
            null
        }
        if (nameError != null) {
            _state.update { it.copy(fullNameError = nameError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            val result = if (current.editingId == null) {
                repository.createAccessEntry(
                    concertId,
                    current.fullName,
                    current.phone,
                    current.note,
                )
            } else {
                repository.updateAccessEntry(
                    concertId,
                    current.editingId,
                    current.fullName,
                    current.phone,
                    current.note,
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update { state ->
                    state.copy(
                        entries = state.entries.filterNot { it.id == result.data.id } + result.data,
                        isSaving = false,
                        message = UiText.Res(R.string.manager_saved),
                        editingId = null,
                        fullName = "",
                        phone = "",
                        note = "",
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun delete(concertId: String, entryId: String) {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.deleteAccessEntry(concertId, entryId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        entries = current.entries.filterNot { it.id == entryId },
                        isSaving = false,
                        message = UiText.Res(R.string.manager_deleted),
                        editingId = current.editingId.takeIf { it != entryId },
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
