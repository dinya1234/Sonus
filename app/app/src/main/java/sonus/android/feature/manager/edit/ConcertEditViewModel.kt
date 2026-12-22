package sonus.android.feature.manager.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ManagerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConcertEditUiState(
    val concertId: String? = null,
    val title: String = "",
    val description: String = "",
    val city: String = "",
    val venue: String = "",
    val startsAt: String = "",
    val titleError: UiText? = null,
    val cityError: UiText? = null,
    val venueError: UiText? = null,
    val startsAtError: UiText? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val saveError: UiError? = null,
    val savedConcertId: String? = null,
)

@HiltViewModel
class ConcertEditViewModel @Inject constructor(
    private val managerRepository: ManagerRepository,
    private val concertRepository: ConcertRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ConcertEditUiState())
    val state: StateFlow<ConcertEditUiState> = _state.asStateFlow()

    fun load(concertId: String?) {
        _state.update {
            it.copy(concertId = concertId, savedConcertId = null, error = null, saveError = null)
        }
        if (concertId == null) return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            when (val result = concertRepository.getConcert(concertId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        title = result.data.title,
                        description = result.data.description.orEmpty(),
                        city = result.data.city,
                        venue = result.data.venue,
                        startsAt = result.data.startsAt,
                        isLoading = false,
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        _state.update { it.copy(title = value, titleError = null, saveError = null) }
    }

    fun onDescriptionChange(value: String) {
        _state.update { it.copy(description = value, saveError = null) }
    }

    fun onCityChange(value: String) {
        _state.update { it.copy(city = value, cityError = null, saveError = null) }
    }

    fun onVenueChange(value: String) {
        _state.update { it.copy(venue = value, venueError = null, saveError = null) }
    }

    fun onStartsAtChange(value: String) {
        _state.update { it.copy(startsAt = value, startsAtError = null, saveError = null) }
    }

    fun save() {
        val current = _state.value
        if (current.isSaving) return

        val titleError = requiredError(current.title)
        val cityError = requiredError(current.city)
        val venueError = requiredError(current.venue)
        val startsAtError = if (ConcertFormatter.isValidIso(current.startsAt)) {
            null
        } else {
            UiText.Res(R.string.manager_datetime_invalid)
        }
        if (titleError != null || cityError != null || venueError != null || startsAtError != null) {
            _state.update {
                it.copy(
                    titleError = titleError,
                    cityError = cityError,
                    venueError = venueError,
                    startsAtError = startsAtError,
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, saveError = null) }
            val result = if (current.concertId == null) {
                managerRepository.createConcert(
                    title = current.title,
                    description = current.description,
                    city = current.city,
                    venue = current.venue,
                    startsAt = current.startsAt,
                )
            } else {
                managerRepository.updateConcert(
                    concertId = current.concertId,
                    title = current.title,
                    description = current.description,
                    city = current.city,
                    venue = current.venue,
                    startsAt = current.startsAt,
                )
            }
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(isSaving = false, savedConcertId = result.data.id, saveError = null)
                }

                is ApiResult.Error -> _state.update { state ->
                    state.copy(
                        isSaving = false,
                        saveError = result.error,
                        titleError = result.error.fieldErrors["title"] ?: state.titleError,
                        cityError = result.error.fieldErrors["city"] ?: state.cityError,
                        venueError = result.error.fieldErrors["venue"] ?: state.venueError,
                        startsAtError = result.error.fieldErrors["startsAt"] ?: state.startsAtError,
                    )
                }
            }
        }
    }

    private fun requiredError(value: String): UiText? =
        if (value.isBlank()) UiText.Res(R.string.error_field_required) else null
}
