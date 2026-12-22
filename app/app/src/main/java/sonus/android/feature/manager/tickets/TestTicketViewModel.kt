package sonus.android.feature.manager.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.TestTicket
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TestTicketUiState(
    val ticket: TestTicket? = null,
    val isLoading: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class TestTicketViewModel @Inject constructor(
    private val repository: ManagerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TestTicketUiState())
    val state: StateFlow<TestTicketUiState> = _state.asStateFlow()

    private var concertId: String? = null
    private var loaded = false

    fun load(id: String) {
        concertId = id
        if (!loaded) {
            loaded = true
            create()
        }
    }

    fun create() {
        val id = concertId ?: return
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = repository.createTestTicket(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(isLoading = false, ticket = result.data, error = null)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }
}
