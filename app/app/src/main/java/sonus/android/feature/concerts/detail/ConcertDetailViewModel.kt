package sonus.android.feature.concerts.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.Concert
import sonus.android.domain.model.Employment
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConcertDetailUiState(
    val concert: Concert? = null,
    val myRole: String? = null,
    val myEmploymentId: String? = null,
    val myEmploymentStatus: String? = null,
    val canManage: Boolean = false,
    val canScan: Boolean = false,
    val canMerch: Boolean = false,
    val isLoading: Boolean = false,
    val error: UiError? = null,
) {
    val canRetry: Boolean get() = error != null && concert == null
}

@HiltViewModel
class ConcertDetailViewModel @Inject constructor(
    private val concertRepository: ConcertRepository,
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(ConcertDetailUiState())
    val state: StateFlow<ConcertDetailUiState> = _state.asStateFlow()

    fun load(concertId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val concertDeferred = async { concertRepository.getConcert(concertId) }
                                    val employmentsDeferred = async { profileRepository.getEmployments() }

            when (val result = concertDeferred.await()) {
                is ApiResult.Success -> {
                    val employments = (employmentsDeferred.await() as? ApiResult.Success)?.data
                        .orEmpty()
                    val mine = myEmployment(employments, concertId)
                    _state.update {
                        it.copy(
                            concert = result.data,
                            myRole = mine?.role,
                            myEmploymentId = mine?.id,
                            myEmploymentStatus = mine?.status,
                            canManage = ConcertRules.canManageConcert(
                                sessionManager.currentUser,
                                employments,
                                concertId,
                            ),
                            canScan = ConcertRules.canScanConcert(
                                sessionManager.currentUser,
                                employments,
                                concertId,
                            ),
                            canMerch = ConcertRules.canMerchConcert(
                                sessionManager.currentUser,
                                employments,
                                concertId,
                            ),
                            isLoading = false,
                            error = null,
                        )
                    }
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = result.error)
                }
            }
        }
    }

    private fun myEmployment(employments: List<Employment>, concertId: String): Employment? =
        employments.firstOrNull { it.concertId == concertId && it.status == ConcertRules.EMPLOYMENT_ACTIVE }
            ?: employments.firstOrNull { it.concertId == concertId }
}
