package gng.android.feature.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gng.android.R
import gng.android.core.ui.ConcertFormatter
import gng.android.core.ui.asString
import gng.android.core.ui.components.ErrorBanner
import gng.android.core.ui.components.ErrorContent
import gng.android.core.ui.components.FieldError
import gng.android.core.ui.components.LoadingContent
import gng.android.domain.model.ConcertDocument
import gng.android.domain.model.DocumentUpload
import gng.android.feature.manager.components.ManagerScaffold
import kotlinx.coroutines.delay

@Composable
fun DocumentsScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var downloadTarget by remember { mutableStateOf<ConcertDocument?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            viewModel.onFileSelected(uriToDocumentUpload(context, uri))
        }
    }
    val savePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val document = downloadTarget
        if (uri != null && document != null) {
            viewModel.download(document, uri.toString())
        }
        downloadTarget = null
    }

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }
    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(NOTICE_DURATION_MS)
            viewModel.consumeMessage()
        }
    }

    ManagerScaffold(
        title = stringResource(R.string.documents_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = viewModel::refresh,
                enabled = !state.isLoading,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.common_refresh),
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading && state.documents.isEmpty() ->
                LoadingContent(Modifier.padding(padding))

            state.error != null && state.documents.isEmpty() -> ErrorContent(
                error = state.error!!,
                onRetry = viewModel::refresh,
                modifier = Modifier.padding(padding),
            )

            else -> Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                ErrorBanner(error = state.actionError)
                if (state.actionError != null) Spacer(Modifier.height(12.dp))
                if (state.message != null) {
                    Text(
                        text = state.message!!.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (state.canEdit) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = viewModel::showTableForm,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.documents_new_table))
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = viewModel::showFileForm,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.documents_new_file))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                } else {
                    Text(
                        text = stringResource(R.string.documents_read_only),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                val documents = state.documents.sortedBy { it.sortOrder }
                if (documents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.documents_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                    )
                }
                documents.forEach { document ->
                    DocumentCard(
                        document = document,
                        canEdit = state.canEdit,
                        isSaving = state.isSaving,
                        onEdit = { viewModel.edit(document) },
                        onDelete = { viewModel.requestDelete(document) },
                        onDownload = {
                            downloadTarget = document
                            val suggested = document.suggestedFileName()
                            savePicker.launch(suggested)
                        },
                    )
                }
            }
        }
    }

    if (state.showForm) {
        DocumentFormDialog(
            state = state,
            viewModel = viewModel,
            onChooseFile = { filePicker.launch("*/*") },
        )
    }
    state.pendingDelete?.let { document ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.documents_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.documents_delete_message,
                        document.title,
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    enabled = !state.isSaving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.documents_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun DocumentCard(
    document: ConcertDocument,
    canEdit: Boolean,
    isSaving: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDownload: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(
                    R.string.documents_meta,
                    documentKindLabel(document),
                    document.sortOrder,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            document.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (document.isFile) {
                document.fileName?.let { fileName ->
                    Text(
                        text = stringResource(R.string.documents_file_name, fileName),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                document.sizeBytes?.let { size ->
                    Text(
                        text = stringResource(R.string.documents_file_size, formatSize(size)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                document.content?.takeIf { it.isNotBlank() }?.let { content ->
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                    )
                }
            }
            document.updatedAt?.let {
                Text(
                    text = stringResource(
                        R.string.documents_updated_at,
                        ConcertFormatter.formatDateTime(it),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canEdit) {
                    val editLabel = stringResource(R.string.a11y_edit_document, document.title)
                    TextButton(
                        onClick = onEdit,
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = editLabel },
                    ) {
                        Text(stringResource(R.string.documents_edit))
                    }
                    Spacer(Modifier.width(4.dp))
                    val deleteLabel = stringResource(R.string.a11y_delete_document, document.title)
                    TextButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = deleteLabel },
                    ) {
                        Text(stringResource(R.string.documents_delete))
                    }
                }
                if (document.isFile) {
                    Spacer(Modifier.width(4.dp))
                    val downloadLabel = stringResource(
                        R.string.a11y_download_document,
                        document.title,
                    )
                    TextButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = downloadLabel },
                    ) {
                        Text(stringResource(R.string.documents_download))
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentFormDialog(
    state: DocumentsUiState,
    viewModel: DocumentsViewModel,
    onChooseFile: () -> Unit,
) {
    val modeLabel = stringResource(
        if (state.formMode == DocumentFormMode.TABLE) {
            R.string.documents_kind_table
        } else {
            R.string.documents_kind_file
        },
    )
    AlertDialog(
        onDismissRequest = viewModel::hideForm,
        title = {
            Text(
                stringResource(
                    if (state.editingId == null) {
                        R.string.documents_form_create
                    } else {
                        R.string.documents_form_edit
                    },
                    modeLabel,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text(stringResource(R.string.documents_field_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::onDescriptionChange,
                    label = { Text(stringResource(R.string.documents_field_description)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.sortOrder,
                    onValueChange = viewModel::onSortOrderChange,
                    label = { Text(stringResource(R.string.documents_field_sort_order)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.formMode == DocumentFormMode.TABLE) {
                    OutlinedTextField(
                        value = state.content,
                        onValueChange = viewModel::onContentChange,
                        label = { Text(stringResource(R.string.documents_field_content)) },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    val chooseLabel = stringResource(R.string.a11y_choose_document_file)
                    OutlinedButton(
                        onClick = onChooseFile,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = chooseLabel },
                    ) {
                        Text(
                            state.selectedFile?.fileName
                                ?: stringResource(R.string.documents_choose_file),
                        )
                    }
                    state.selectedFile?.let { file ->
                        Text(
                            text = stringResource(
                                R.string.documents_file_size,
                                formatSize(file.sizeBytes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                FieldError(text = state.formError, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = viewModel::hideForm,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun documentKindLabel(document: ConcertDocument): String = stringResource(
    if (document.isFile) R.string.documents_kind_file else R.string.documents_kind_table,
)

private fun ConcertDocument.suggestedFileName(): String =
    (fileName ?: "$title.bin")
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .ifBlank { "document" }

@Composable
private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> stringResource(
        R.string.documents_size_mib,
        bytes / (1024.0 * 1024.0),
    )

    bytes >= 1024L -> stringResource(R.string.documents_size_kib, bytes / 1024.0)
    else -> stringResource(R.string.documents_size_bytes, bytes)
}

private fun uriToDocumentUpload(context: Context, uri: Uri): DocumentUpload {
    var fileName = "document"
    var size = 0L
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
            if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
        }
    }
    return DocumentUpload(
        uri = uri.toString(),
        fileName = fileName,
        contentType = context.contentResolver.getType(uri),
        sizeBytes = size,
    )
}

private const val NOTICE_DURATION_MS = 2_500L
