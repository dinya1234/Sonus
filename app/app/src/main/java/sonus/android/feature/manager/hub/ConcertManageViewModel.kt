package sonus.android.feature.manager.hub

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ManagerRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertStats
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConcertManageUiState(
    val concert: Concert? = null,
    val stats: ConcertStats? = null,
    val canManage: Boolean = false,
    val pinnedText: String = "",
    val contacts: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
) {
    val availableStatuses: List<String>
        get() = concert?.let { ConcertRules.allowedStatusTransitions(it.status) }.orEmpty()
}

@HiltViewModel
class ConcertManageViewModel @Inject constructor(
    private val managerRepository: ManagerRepository,
    private val concertRepository: ConcertRepository,
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(ConcertManageUiState())
    val state: StateFlow<ConcertManageUiState> = _state.asStateFlow()

    fun load(concertId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, actionError = null) }
            val concertDeferred = async { managerRepository.getStats(concertId) }
            val employmentsDeferred = async { profileRepository.getEmployments() }
            val concertResult = async { concertRepository.getConcert(concertId) }

            val statsResult = concertDeferred.await()
            val employmentsResult = employmentsDeferred.await()
            val concert = concertResult.await()

            val employments = (employmentsResult as? ApiResult.Success)?.data.orEmpty()
            val allowed = ConcertRules.canManageConcert(
                sessionManager.currentUser,
                employments,
                concertId,
            )

            _state.update { current ->
                var next = current.copy(isLoading = false, canManage = allowed)
                when (concert) {
                    is ApiResult.Success -> next = next.copy(
                        concert = concert.data,
                        pinnedText = concert.data.pinnedText.orEmpty(),
                        contacts = concert.data.contacts.orEmpty(),
                    )

                    is ApiResult.Error -> next = next.copy(error = concert.error)
                }
                when (statsResult) {
                    is ApiResult.Success -> next = next.copy(stats = statsResult.data)
                    is ApiResult.Error -> if (next.error == null) {
                        next = next.copy(error = statsResult.error)
                    }
                }
                if (!allowed) {
                    next = next.copy(error = UiError(ErrorKind.FORBIDDEN))
                }
                next
            }
        }
    }

    fun onPinnedTextChange(value: String) {
        _state.update { it.copy(pinnedText = value, actionError = null, message = null) }
    }

    fun onContactsChange(value: String) {
        _state.update { it.copy(contacts = value, actionError = null, message = null) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun savePinned(concertId: String) {
        runAction {
            managerRepository.updatePinnedInfo(
                concertId = concertId,
                pinnedText = _state.value.pinnedText.trim(),
                contacts = _state.value.contacts.trim(),
            )
        }
    }

    fun changeStatus(concertId: String, status: String) {
        if (_state.value.isSaving) return
        val allowed = _state.value.concert
            ?.let { ConcertRules.allowedStatusTransitions(it.status) }
            .orEmpty()
        if (status !in allowed) return
        runAction { managerRepository.changeStatus(concertId, status) }
    }

    private fun runAction(
        block: suspend () -> ApiResult<Concert>,
    ) {
        if (_state.value.concert == null || _state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = block()) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            concert = result.data,
                            pinnedText = result.data.pinnedText.orEmpty(),
                            contacts = result.data.contacts.orEmpty(),
                            message = UiText.Res(R.string.manager_saved),
                        )
                    }
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }
}
