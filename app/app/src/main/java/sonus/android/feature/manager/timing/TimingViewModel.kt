package sonus.android.feature.manager.timing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.TimingEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TimingUiState(
    val entries: List<TimingEntry> = emptyList(),
    val title: String = "",
    val description: String = "",
    val type: String = "OTHER",
    val startsAt: String = "",
    val endsAt: String = "",
    val sortOrder: String = "0",
    val editingId: String? = null,
    val titleError: UiText? = null,
    val startsAtError: UiText? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
)

@HiltViewModel
class TimingViewModel @Inject constructor(
    private val repository: ManagerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TimingUiState())
    val state: StateFlow<TimingUiState> = _state.asStateFlow()

    fun load(concertId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = repository.getTiming(concertId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(entries = result.data, isLoading = false, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        _state.update { it.copy(title = value, titleError = null, actionError = null) }
    }

    fun onDescriptionChange(value: String) {
        _state.update { it.copy(description = value, actionError = null) }
    }

    fun onTypeChange(value: String) {
        _state.update { it.copy(type = value, actionError = null) }
    }

    fun onStartsAtChange(value: String) {
        _state.update { it.copy(startsAt = value, startsAtError = null, actionError = null) }
    }

    fun onEndsAtChange(value: String) {
        _state.update { it.copy(endsAt = value, actionError = null) }
    }

    fun onSortOrderChange(value: String) {
        _state.update { it.copy(sortOrder = value, actionError = null) }
    }

    fun startEdit(entry: TimingEntry) {
        _state.update {
            it.copy(
                editingId = entry.id,
                title = entry.title,
                description = entry.description.orEmpty(),
                type = entry.type,
                startsAt = entry.startsAt,
                endsAt = entry.endsAt.orEmpty(),
                sortOrder = entry.sortOrder.toString(),
                titleError = null,
                startsAtError = null,
                actionError = null,
            )
        }
    }

    fun clearForm() {
        _state.update {
            it.copy(
                editingId = null,
                title = "",
                description = "",
                type = "OTHER",
                startsAt = "",
                endsAt = "",
                sortOrder = "0",
                titleError = null,
                startsAtError = null,
            )
        }
    }

    fun save(concertId: String) {
        val current = _state.value
        if (current.isSaving) return
        val titleError = if (current.title.isBlank()) {
            UiText.Res(R.string.error_field_required)
        } else {
            null
        }
        val startsAtError = if (ConcertFormatter.isValidIso(current.startsAt)) {
            null
        } else {
            UiText.Res(R.string.manager_datetime_invalid)
        }
        if (titleError != null || startsAtError != null) {
            _state.update { it.copy(titleError = titleError, startsAtError = startsAtError) }
            return
        }
        val sortOrder = current.sortOrder.trim().toIntOrNull() ?: 0

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            val result = if (current.editingId == null) {
                repository.createTiming(
                    concertId,
                    current.title,
                    current.description,
                    current.type,
                    current.startsAt,
                    current.endsAt,
                    sortOrder,
                )
            } else {
                repository.updateTiming(
                    concertId,
                    current.editingId,
                    current.title,
                    current.description,
                    current.type,
                    current.startsAt,
                    current.endsAt,
                    sortOrder,
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update { state ->
                    state.copy(
                        entries = (state.entries.filterNot { it.id == result.data.id } + result.data)
                            .sortedBy { it.sortOrder },
                        isSaving = false,
                        message = UiText.Res(R.string.manager_saved),
                        editingId = null,
                        title = "",
                        description = "",
                        type = "OTHER",
                        startsAt = "",
                        endsAt = "",
                        sortOrder = "0",
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun delete(concertId: String, timingId: String) {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = repository.deleteTiming(concertId, timingId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        entries = current.entries.filterNot { it.id == timingId },
                        isSaving = false,
                        message = UiText.Res(R.string.manager_deleted),
                        editingId = current.editingId.takeIf { it != timingId },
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
