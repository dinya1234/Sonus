package sonus.android.feature.manager.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.TicketFileParser
import sonus.android.domain.TicketImportParser
import sonus.android.domain.model.TicketImportResult
import sonus.android.domain.model.TicketRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TicketImportUiState(
    val rawJson: String = "",
    val parseError: UiText? = null,
    val result: TicketImportResult? = null,
    val isImporting: Boolean = false,
    val error: UiError? = null,
    val loadedFileName: String? = null,
)

@HiltViewModel
class TicketImportViewModel @Inject constructor(
    private val repository: ManagerRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TicketImportUiState())
    val state: StateFlow<TicketImportUiState> = _state.asStateFlow()

    fun onJsonChange(value: String) {
        _state.update {
            it.copy(
                rawJson = value,
                parseError = null,
                result = null,
                error = null,
                loadedFileName = null,
            )
        }
    }

    fun loadFile(fileName: String?, content: String) {
        when (val parsed = TicketFileParser.parse(fileName, content)) {
            is TicketFileParser.Result.JsonText -> _state.update {
                it.copy(
                    rawJson = parsed.rawJson,
                    parseError = null,
                    result = null,
                    error = null,
                    loadedFileName = fileName,
                )
            }

            TicketFileParser.Result.Empty -> _state.update {
                it.copy(
                    parseError = UiText.Res(R.string.manager_tickets_file_empty),
                    result = null,
                    error = null,
                    loadedFileName = fileName,
                )
            }
        }
    }

    fun import(concertId: String) {
        if (_state.value.isImporting) return
        when (val parsed = TicketImportParser.parse(_state.value.rawJson)) {
            is TicketImportParser.Result.Valid -> if (parsed.tickets.isEmpty()) {
                _state.update {
                    it.copy(
                        result = TicketImportResult(
                            concertId = concertId,
                            imported = 0,
                            skipped = parsed.skipped,
                        ),
                        parseError = null,
                        error = null,
                    )
                }
            } else {
                importValid(concertId, parsed.tickets, parsed.skipped)
            }
            TicketImportParser.Result.InvalidJson -> _state.update {
                it.copy(parseError = UiText.Res(R.string.manager_tickets_invalid_json))
            }

            TicketImportParser.Result.InvalidRows -> _state.update {
                it.copy(parseError = UiText.Res(R.string.manager_tickets_invalid_rows))
            }

            TicketImportParser.Result.Empty -> _state.update {
                it.copy(parseError = UiText.Res(R.string.manager_tickets_empty))
            }

            TicketImportParser.Result.TooMany -> _state.update {
                it.copy(parseError = UiText.Res(R.string.manager_tickets_too_many))
            }
        }
    }

    private fun importValid(
        concertId: String,
        tickets: List<TicketRow>,
        localSkipped: Int,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(isImporting = true, error = null, parseError = null) }
            when (val result = repository.importTickets(concertId, tickets)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        isImporting = false,
                        result = result.data.copy(skipped = result.data.skipped + localSkipped),
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isImporting = false, error = result.error)
                }
            }
        }
    }
}
