package sonus.android.feature.documents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.DocumentFileWriter
import sonus.android.data.repository.DocumentRepository
import sonus.android.data.repository.MAX_DOCUMENT_BYTES
import sonus.android.domain.model.ConcertDocument
import sonus.android.domain.model.DocumentUpload
import sonus.android.domain.model.DownloadedDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DocumentFormMode { TABLE, FILE }

data class DocumentsUiState(
    val documents: List<ConcertDocument> = emptyList(),
    val canEdit: Boolean = false,
    val isLoading: Boolean = false,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
    val showForm: Boolean = false,
    val formMode: DocumentFormMode = DocumentFormMode.TABLE,
    val editingId: String? = null,
    val title: String = "",
    val description: String = "",
    val content: String = "",
    val sortOrder: String = "0",
    val selectedFile: DocumentUpload? = null,
    val formError: UiText? = null,
    val isSaving: Boolean = false,
    val pendingDelete: ConcertDocument? = null,
)

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentRepository,
    private val fileWriter: DocumentFileWriter,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(DocumentsUiState())
    val state: StateFlow<DocumentsUiState> = _state.asStateFlow()

    private var concertId: String? = null

    fun load(id: String) {
        concertId = id
        val user = sessionManager.currentUser
        val canEdit = user?.isAdmin == true || user?.isManager == true
        viewModelScope.launch {
            _state.update {
                it.copy(
                    canEdit = canEdit,
                    isLoading = true,
                    error = null,
                    actionError = null,
                    showForm = false,
                    pendingDelete = null,
                )
            }
            loadDocuments(id)
        }
    }

    fun refresh() {
        val id = concertId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            loadDocuments(id)
        }
    }

    private suspend fun loadDocuments(id: String) {
        when (val result = repository.getDocuments(id)) {
            is ApiResult.Success -> _state.update {
                it.copy(documents = result.data, isLoading = false, error = null)
            }

            is ApiResult.Error -> _state.update {
                it.copy(isLoading = false, error = result.error)
            }
        }
    }

    fun showTableForm() = openForm(DocumentFormMode.TABLE, null)

    fun showFileForm() = openForm(DocumentFormMode.FILE, null)

    fun edit(document: ConcertDocument) = openForm(
        if (document.isFile) DocumentFormMode.FILE else DocumentFormMode.TABLE,
        document,
    )

    private fun openForm(mode: DocumentFormMode, document: ConcertDocument?) {
        _state.update {
            it.copy(
                showForm = true,
                formMode = mode,
                editingId = document?.id,
                title = document?.title.orEmpty(),
                description = document?.description.orEmpty(),
                content = document?.content.orEmpty(),
                sortOrder = (document?.sortOrder ?: 0).toString(),
                selectedFile = null,
                formError = null,
                actionError = null,
            )
        }
    }

    fun hideForm() {
        _state.update { it.copy(showForm = false, isSaving = false, formError = null) }
    }

    fun onTitleChange(value: String) =
        _state.update { it.copy(title = value, formError = null) }

    fun onDescriptionChange(value: String) =
        _state.update { it.copy(description = value, formError = null) }

    fun onContentChange(value: String) =
        _state.update { it.copy(content = value, formError = null) }

    fun onSortOrderChange(value: String) =
        _state.update { it.copy(sortOrder = value, formError = null) }

    fun onFileSelected(file: DocumentUpload?) {
        _state.update { it.copy(selectedFile = file, formError = null) }
    }

    fun save() {
        val id = concertId ?: return
        val current = _state.value
        if (current.isSaving) return

        val title = current.title.trim()
        val description = current.description.takeIf { it.isNotBlank() }
        val sortOrder = current.sortOrder.trim().toIntOrNull() ?: 0
        val formError = when {
            title.isEmpty() -> UiText.Res(R.string.documents_validation_title)
            current.formMode == DocumentFormMode.TABLE &&
                current.content.isBlank() -> UiText.Res(R.string.documents_validation_content)

            current.formMode == DocumentFormMode.FILE && current.selectedFile == null &&
                current.editingId == null -> UiText.Res(R.string.documents_validation_file)

            (current.selectedFile?.sizeBytes ?: 0L) > MAX_DOCUMENT_BYTES ->
                UiText.Res(R.string.documents_file_too_large)

            else -> null
        }
        if (formError != null) {
            _state.update { it.copy(formError = formError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, formError = null, actionError = null) }
            val result = saveDocument(id, current, title, description, sortOrder)
            when (result) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            message = UiText.Res(
                                if (current.editingId == null) {
                                    R.string.documents_created
                                } else {
                                    R.string.documents_updated
                                },
                            ),
                            showForm = false,
                            isSaving = false,
                        )
                    }
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    private suspend fun saveDocument(
        concertId: String,
        current: DocumentsUiState,
        title: String,
        description: String?,
        sortOrder: Int,
    ): ApiResult<ConcertDocument> {
        val editingId = current.editingId
        if (editingId == null) {
            return if (current.formMode == DocumentFormMode.TABLE) {
                repository.createTable(
                    concertId,
                    title,
                    description,
                    current.content,
                    sortOrder,
                )
            } else {
                repository.createFile(
                    concertId,
                    title,
                    description,
                    sortOrder,
                    current.selectedFile!!,
                )
            }
        }
        if (current.formMode == DocumentFormMode.TABLE) {
            return repository.updateDocument(
                concertId,
                editingId,
                title,
                description,
                current.content,
                sortOrder,
            )
        }

                return when (
            val metadata = repository.updateDocument(
                concertId,
                editingId,
                title,
                description,
                null,
                sortOrder,
            )
        ) {
            is ApiResult.Error -> metadata
            is ApiResult.Success -> {
                val file = current.selectedFile
                if (file == null) {
                    metadata
                } else {
                    repository.updateFile(concertId, editingId, file)
                }
            }
        }
    }

    fun requestDelete(document: ConcertDocument) {
        _state.update { it.copy(pendingDelete = document, actionError = null) }
    }

    fun dismissDelete() {
        _state.update { it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val id = concertId ?: return
        val documentId = _state.value.pendingDelete?.id ?: return
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null) }
            when (val result = repository.deleteDocument(id, documentId)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            pendingDelete = null,
                            isSaving = false,
                            message = UiText.Res(R.string.documents_deleted),
                        )
                    }
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = result.error)
                }
            }
        }
    }

    fun download(document: ConcertDocument, targetUri: String) {
        val id = concertId ?: return
        if (targetUri.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(actionError = null) }
            val fileName = document.fileName?.takeIf { it.isNotBlank() }
                ?: "${document.title}.bin"
            when (
                val result = repository.downloadDocument(
                    concertId = id,
                    documentId = document.id,
                    fileName = fileName,
                    contentType = document.contentType.orEmpty(),
                )
            ) {
                is ApiResult.Success -> try {
                    fileWriter.write(targetUri, result.data.bytes)
                    _state.update {
                        it.copy(message = UiText.Res(R.string.documents_downloaded))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update {
                        it.copy(
                            actionError = UiError(
                                ErrorKind.UNKNOWN,
                                message = UiText.Res(R.string.documents_download_error),
                            ),
                        )
                    }
                }

                is ApiResult.Error -> _state.update { it.copy(actionError = result.error) }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun reload(id: String) {
        when (val result = repository.getDocuments(id)) {
            is ApiResult.Success -> _state.update {
                it.copy(documents = result.data, isLoading = false, isSaving = false)
            }

            is ApiResult.Error -> _state.update {
                it.copy(isSaving = false, actionError = result.error)
            }
        }
    }
}
