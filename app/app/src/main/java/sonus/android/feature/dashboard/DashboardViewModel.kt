package sonus.android.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.DashboardRepository
import sonus.android.domain.model.EmploymentDashboard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val dashboard: EmploymentDashboard? = null,
    val isLoading: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    private var employmentId: String? = null

    fun load(id: String) {
        employmentId = id
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = dashboardRepository.getDashboard(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(dashboard = result.data, isLoading = false, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    fun refresh() {
        employmentId?.let(::load)
    }
}
