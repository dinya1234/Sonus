package sonus.android.feature.scan

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ProfileRepository
import sonus.android.data.repository.ScanRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.TicketScanResult
import sonus.android.domain.model.TimingEntry
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class CameraScanOverlay(
    val code: String,
    val result: TicketScanResult? = null,
    val error: UiError? = null,
    val scannedAt: String? = null,
)

data class ScannerUiState(
    val mode: String = ScannerViewModel.MODE_TICKETS,
    val code: String = "",
    val codeError: UiText? = null,
    val lastScan: TicketScanResult? = null,
    val stats: ConcertStats? = null,
    val accessEntries: List<AccessEntry> = emptyList(),
    val timing: List<TimingEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isChecking: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
    val cameraOverlay: CameraScanOverlay? = null,
)

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val scanRepository: ScanRepository,
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private var concertId: String? = null

    fun load(id: String) {
        concertId = id
        viewModelScope.launch {
            _state.update {
                it.copy(isLoading = true, error = null, actionError = null, message = null)
            }
            val employments = profileRepository.getEmployments()
            val allowed = ConcertRules.canScanConcert(
                sessionManager.currentUser,
                (employments as? ApiResult.Success)?.data.orEmpty(),
                id,
            )
            if (!allowed) {
                _state.update { it.copy(isLoading = false, error = UiError(ErrorKind.FORBIDDEN)) }
                return@launch
            }
            loadData(id)
        }
    }

    fun refresh() {
        val id = concertId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            loadData(id)
        }
    }

    fun onModeChange(mode: String) {
        _state.update { it.copy(mode = mode, actionError = null, message = null) }
    }

    fun onCodeChange(value: String) {
        _state.update { it.copy(code = value, codeError = null, actionError = null) }
    }

    fun verify() = verifyCode(_state.value.code, fromCamera = false)

    fun onQrScanned(value: String) {
        val code = value.trim()
        if (code.isEmpty()) return
        val current = _state.value
        if (current.isChecking || current.cameraOverlay != null) return
        _state.update { it.copy(code = code, codeError = null) }
        verifyCode(code, fromCamera = true)
    }

    fun dismissCameraOverlay() {
        _state.update { it.copy(cameraOverlay = null) }
    }

    fun checkEntry(entryId: String) {
        val id = concertId ?: return
        if (_state.value.isChecking) return
        viewModelScope.launch {
            _state.update { it.copy(isChecking = true, actionError = null, message = null) }
            when (val result = scanRepository.checkAccessListEntry(id, entryId)) {
                is ApiResult.Success -> {
                    _state.update { current ->
                        current.copy(
                            isChecking = false,
                            accessEntries = current.accessEntries.map {
                                if (it.id == result.data.id) result.data else it
                            },
                            message = UiText.Res(R.string.scanner_access_checked),
                        )
                    }
                    refreshStats(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isChecking = false, actionError = scanError(result.error))
                }
            }
        }
    }

    fun onCameraDenied() =
        setCameraError(R.string.scanner_camera_denied)

    fun onCameraError() =
        setCameraError(R.string.scanner_camera_unavailable)

    private fun setCameraError(@StringRes messageRes: Int) {
        _state.update {
            it.copy(
                actionError = UiError(
                    kind = ErrorKind.FORBIDDEN,
                    message = UiText.Res(messageRes),
                ),
            )
        }
    }

    private fun verifyCode(rawCode: String, fromCamera: Boolean) {
        val id = concertId ?: return
        val code = rawCode.trim()
        if (code.isEmpty()) {
            _state.update { it.copy(codeError = UiText.Res(R.string.error_field_required)) }
            return
        }
        if (_state.value.isChecking) return
        val scannedAt = Instant.now().toString()
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isChecking = true,
                    codeError = null,
                    actionError = null,
                    lastScan = null,
                    message = null,
                )
            }
            when (val result = scanRepository.verifyTicket(id, code)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            isChecking = false,
                            lastScan = result.data,
                            message = UiText.Res(
                                if (result.data.used) {
                                    R.string.scanner_ticket_used
                                } else {
                                    R.string.scanner_ticket_accepted
                                },
                            ),
                            cameraOverlay = if (fromCamera) {
                                CameraScanOverlay(
                                    code = code,
                                    result = result.data,
                                    scannedAt = result.data.usedAt ?: scannedAt,
                                )
                            } else {
                                it.cameraOverlay
                            },
                        )
                    }
                    refreshStats(id)
                }

                is ApiResult.Error -> {
                    val error = scanError(result.error)
                    _state.update {
                        it.copy(
                            isChecking = false,
                            actionError = error,
                            cameraOverlay = if (fromCamera) {
                                CameraScanOverlay(
                                    code = code,
                                    error = error,
                                    scannedAt = scannedAt,
                                )
                            } else {
                                it.cameraOverlay
                            },
                        )
                    }
                }
            }
        }
    }

    private suspend fun loadData(id: String) = coroutineScope {
        val statsDeferred = async { scanRepository.getStats(id) }
        val accessDeferred = async { scanRepository.getAccessList(id) }
        val timingDeferred = async { scanRepository.getTiming(id) }

        val statsResult = statsDeferred.await()
        val accessResult = accessDeferred.await()
        val timingResult = timingDeferred.await()

        _state.update { current ->
            var next = current.copy(isLoading = false)
            when (statsResult) {
                is ApiResult.Success -> next = next.copy(stats = statsResult.data)
                is ApiResult.Error -> if (next.error == null) {
                    next = next.copy(error = statsResult.error)
                }
            }
            when (accessResult) {
                is ApiResult.Success -> next = next.copy(accessEntries = accessResult.data)
                is ApiResult.Error -> if (next.error == null) {
                    next = next.copy(error = accessResult.error)
                }
            }
            when (timingResult) {
                is ApiResult.Success -> next = next.copy(timing = timingResult.data)
                is ApiResult.Error -> if (next.error == null) {
                    next = next.copy(error = timingResult.error)
                }
            }
            next
        }
    }

    private suspend fun refreshStats(id: String) {
        when (val result = scanRepository.getStats(id)) {
            is ApiResult.Success -> _state.update { it.copy(stats = result.data) }
            is ApiResult.Error -> Unit
        }
    }

    private fun scanError(error: UiError): UiError = when (error.code) {
        CODE_TICKET_ALREADY_USED -> error.copy(message = UiText.Res(R.string.scanner_ticket_used))
        CODE_SCAN_NOT_OPEN -> error.copy(message = UiText.Res(R.string.scanner_scan_not_open))
        CODE_NOT_ASSIGNED -> error.copy(message = UiText.Res(R.string.scanner_not_assigned))
        else -> error
    }

    companion object {
        const val MODE_TICKETS = "TICKETS"
        const val MODE_ACCESS = "ACCESS"
        const val MODE_TIMING = "TIMING"

        const val CODE_TICKET_ALREADY_USED = "TICKET_ALREADY_USED"
        const val CODE_SCAN_NOT_OPEN = "SCAN_NOT_OPEN"
        const val CODE_NOT_ASSIGNED = "NOT_ASSIGNED"
    }
}
