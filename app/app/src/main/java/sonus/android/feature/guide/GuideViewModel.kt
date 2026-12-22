package sonus.android.feature.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.DashboardRepository
import sonus.android.domain.model.EmploymentGuide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GuideUiState(
    val guide: EmploymentGuide? = null,
    val isLoading: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class GuideViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(GuideUiState())
    val state: StateFlow<GuideUiState> = _state.asStateFlow()

    fun load(employmentId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = dashboardRepository.getGuide(employmentId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(guide = result.data, isLoading = false, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }
}
