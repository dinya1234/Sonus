package sonus.android.feature.chat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.ChatAttachment
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.DownloadedAttachment
import sonus.android.feature.manager.components.ManagerScaffold
import java.io.File

@Composable
fun ChatMessagesScreen(
    chatId: String,
    onBack: () -> Unit,
    viewModel: ChatMessagesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        viewModel.addAttachments(uris.map { uri -> uriToDraft(context, uri) })
    }

    LaunchedEffect(chatId) {
        viewModel.load(chatId)
    }
    LaunchedEffect(state.pendingOpenAttachment) {
        state.pendingOpenAttachment?.let { attachment ->
            openAttachment(context, attachment)
            viewModel.onAttachmentOpened()
        }
    }

    ManagerScaffold(
        title = chatTitle(state.chat),
        onBack = onBack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.common_refresh),
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading && state.messages.isEmpty() -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.messages.isEmpty() -> ErrorContent(
                error = state.error!!,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(padding),
            )

            else -> Column(
                modifier = Modifier.padding(padding).fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { PresenceLine(state) }

                    state.error?.let { error ->
                        item { ErrorBanner(error = error) }
                    }

                    if (state.hasNext) {
                        item {
                            OutlinedButton(
                                onClick = viewModel::loadMore,
                                enabled = state.canLoadMore,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.common_load_more))
                            }
                        }
                    } else if (state.messages.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.message_all_loaded),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (state.isLoadingMore) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                    }

                    state.loadMoreError?.let { error ->
                        item {
                            ErrorContent(
                                error = error,
                                onRetry = viewModel::retryMore,
                                modifier = Modifier.height(120.dp),
                            )
                        }
                    }

                    if (state.messages.isEmpty() && !state.isLoading && state.error == null) {
                        item {
                            Text(
                                text = stringResource(R.string.message_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                            )
                        }
                    }

                                        items(state.visibleMessages, key = { it.id }) { message ->
                        MessageBubble(
                            message = message,
                            isMine = message.sender.id == state.currentUserId,
                            readByOthers = state.readBy.isNotEmpty(),
                            onEdit = { viewModel.startEdit(message) },
                            onDelete = { viewModel.requestDelete(message) },
                            onDownload = { attachment -> viewModel.downloadAttachment(attachment) },
                        )
                    }
                }

                TypingLine(state)

                if (state.sendError != null) {
                    ErrorBanner(error = state.sendError!!)
                    TextButton(
                        onClick = viewModel::dismissSendError,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.common_ok))
                    }
                }

                state.attachmentError?.let { error ->
                    Text(
                        text = error.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    TextButton(
                        onClick = viewModel::dismissAttachmentError,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.common_ok))
                    }
                }

                Composer(
                    state = state,
                    onTextChange = viewModel::onDraftChange,
                    onAttach = { filePicker.launch("*/*") },
                    onRemoveAttachment = viewModel::removeAttachment,
                    onSend = viewModel::send,
                    onEditChange = viewModel::onEditingTextChange,
                    onSaveEdit = viewModel::saveEdit,
                    onCancelEdit = viewModel::cancelEdit,
                )
            }
        }
    }

    state.pendingDelete?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.message_delete_title)) },
            text = { Text(stringResource(R.string.message_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.message_delete_confirm))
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
private fun PresenceLine(state: ChatMessagesUiState) {
    val members = state.chat?.members.orEmpty()
    val online = members.filter { member ->
        state.presence[member.id]?.online == true
    }
    val text = when {
        online.isEmpty() -> stringResource(R.string.chats_offline)
        else -> stringResource(R.string.chats_online) + ": " +
            online.joinToString { it.fullName }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TypingLine(state: ChatMessagesUiState) {
    if (state.typingUsers.isEmpty()) return
    val names = state.chat?.members.orEmpty()
        .filter { it.id in state.typingUsers }
        .map { it.fullName }
    val text = if (names.size == 1) {
        stringResource(R.string.typing_someone)
    } else {
        stringResource(
            R.string.typing_many,
            names.joinToString().ifBlank { state.typingUsers.size.toString() },
        )
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun Composer(
    state: ChatMessagesUiState,
    onTextChange: (String) -> Unit,
    onAttach: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onSend: () -> Unit,
    onEditChange: (String) -> Unit,
    onSaveEdit: () -> Unit,
    onCancelEdit: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (state.attachments.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                state.attachments.forEach { file ->
                    val removeLabel = stringResource(
                        R.string.a11y_remove_attachment,
                        file.fileName,
                    )
                    TextButton(
                        onClick = { onRemoveAttachment(file.uri) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = removeLabel },
                    ) {
                        Text(
                            text = file.fileName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (state.editingId != null) {
            OutlinedTextField(
                value = state.editingText,
                onValueChange = onEditChange,
                label = { Text(stringResource(R.string.message_edit_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSaveEdit,
                    enabled = state.editingText.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.message_save))
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onCancelEdit,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.message_cancel_edit))
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.draft,
                    onValueChange = onTextChange,
                    label = { Text(stringResource(R.string.message_hint)) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onAttach,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = stringResource(R.string.message_attach),
                    )
                }
                Button(
                    onClick = onSend,
                    enabled = !state.isSending &&
                        (state.draft.isNotBlank() || state.attachments.isNotEmpty()),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.message_send))
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    readByOthers: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDownload: (ChatAttachment) -> Unit,
) {
    val author = if (isMine) {
        stringResource(R.string.chat_message_you)
    } else {
        message.sender.fullName
    }
    val editLabel = stringResource(R.string.a11y_edit_message, author)
    val deleteLabel = stringResource(R.string.a11y_delete_message, author)
    val bubbleColor = if (isMine) Color(0xFF3A3A3A) else Color(0xFF2B2B2B)
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.82f),
            shape = bubbleShape,
            colors = CardDefaults.cardColors(containerColor = bubbleColor),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = author,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ConcertFormatter.formatDateTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (message.text.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (message.editedAt != null) {
                    Text(
                        text = stringResource(R.string.message_edited),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (message.attachments.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                }
                message.attachments.forEach { attachment ->
                    val openLabel = stringResource(
                        R.string.a11y_open_attachment,
                        attachment.fileName,
                    )
                    TextButton(
                        onClick = { onDownload(attachment) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = openLabel },
                    ) {
                        Text(
                            text = stringResource(
                                R.string.message_attachment_name,
                                attachment.fileName,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (isMine && readByOthers) {
                    Text(
                        text = stringResource(R.string.read_receipt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isMine) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = editLabel },
                        ) {
                            Text(stringResource(R.string.message_edit))
                        }
                        TextButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = deleteLabel },
                        ) {
                            Text(stringResource(R.string.message_delete))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun chatTitle(chat: ChatSummary?): String {
    val type = when (chat?.type) {
        "DIRECT", "PRIVATE" -> stringResource(R.string.chat_type_direct)
        "GROUP" -> stringResource(R.string.chat_type_group)
        else -> chat?.type.orEmpty()
    }
    return chat?.title?.takeIf { it.isNotBlank() } ?: type
}

private fun uriToDraft(context: Context, uri: Uri): AttachmentDraft {
    var fileName = "attachment"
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
    return AttachmentDraft(
        uri = uri.toString(),
        fileName = fileName,
        contentType = context.contentResolver.getType(uri),
        sizeBytes = size,
    )
}

private fun openAttachment(context: Context, attachment: DownloadedAttachment) {
    val safeName = attachment.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        .ifBlank { "attachment" }
    val directory = File(context.cacheDir, "chat_attachments").apply { mkdirs() }
    val file = File(directory, safeName)
    file.writeBytes(attachment.bytes)
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, attachment.contentType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
