package sonus.android.feature.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.DirectoryUser
import kotlinx.coroutines.delay

@Composable
fun ChatListScreen(
    onOpenChat: (String) -> Unit,
    viewModel: ChatListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.pendingOpenChatId) {
        state.pendingOpenChatId?.let { chatId ->
            onOpenChat(chatId)
            viewModel.onChatOpened()
        }
    }
    LaunchedEffect(state.notice) {
        if (state.notice != null) {
            delay(NOTICE_DURATION_MS)
            viewModel.dismissNotice()
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = viewModel::showCreateDialog,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chats_new))
            }
            Spacer(Modifier.size(8.dp))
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
        }
        Spacer(Modifier.height(8.dp))

        when {
            state.isLoading && !state.hasItems -> Box(Modifier.weight(1f)) {
                LoadingContent()
            }

            state.error != null && !state.hasItems -> Box(Modifier.weight(1f)) {
                ErrorContent(
                    error = state.error!!,
                    onRetry = viewModel::retry,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { SearchControls(state = state, viewModel = viewModel) }
                state.notice?.let { notice ->
                    item {
                        Text(
                            text = notice.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                state.error?.let { error ->
                    item { ErrorBanner(error = error) }
                }

                when (state.mode) {
                    ChatSearchMode.CHATS -> items(state.chats, key = { it.id }) { chat ->
                        ChatCard(
                            chat = chat,
                            canManage = state.canManageChats,
                            onOpen = { onOpenChat(chat.id) },
                            onRename = { viewModel.requestRename(chat) },
                            onDelete = { viewModel.requestDelete(chat) },
                            onManageParticipants = { viewModel.requestParticipants(chat) },
                        )
                    }

                    ChatSearchMode.MESSAGES -> items(state.messages, key = { it.id }) { message ->
                        MessageResultCard(
                            message = message,
                            onOpen = { onOpenChat(message.chatId) },
                        )
                    }
                }

                if (!state.hasItems && !state.isLoading && state.error == null) {
                    item {
                        val emptyText = if (state.query.isNotBlank() &&
                            state.mode == ChatSearchMode.MESSAGES
                        ) {
                            stringResource(R.string.chats_search_empty)
                        } else {
                            stringResource(R.string.chats_empty)
                        }
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        )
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

                if (state.isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                }

                if (state.hasItems) {
                    item {
                        if (state.hasNext) {
                            OutlinedButton(
                                onClick = viewModel::loadMore,
                                enabled = state.canLoadMore,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.common_load_more))
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.chats_all_loaded),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showCreateDialog) {
        CreateChatDialog(state = state, viewModel = viewModel)
    }
    if (state.pendingParticipants != null) {
        ManageParticipantsDialog(state = state, viewModel = viewModel)
    }
    state.pendingDelete?.let { chat ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.chat_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.chat_delete_message,
                        chat.title ?: chatTypeLabel(chat.type),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_delete_confirm))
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
    state.pendingRename?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissRename,
            title = { Text(stringResource(R.string.chat_rename_title)) },
            text = {
                OutlinedTextField(
                    value = state.renameText,
                    onValueChange = viewModel::onRenameTextChange,
                    label = { Text(stringResource(R.string.chat_rename_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmRename,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissRename,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun SearchControls(
    state: ChatListUiState,
    viewModel: ChatListViewModel,
) {
    Column {
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            label = { Text(stringResource(R.string.chats_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { viewModel.selectMode(ChatSearchMode.CHATS) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chats_search_chats))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = { viewModel.selectMode(ChatSearchMode.MESSAGES) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chats_search_messages))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { viewModel.search(state.mode) },
                enabled = !state.isLoading,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chats_search))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = viewModel::clearSearch,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chats_clear_search))
            }
        }
    }
}

@Composable
private fun ChatCard(
    chat: ChatSummary,
    canManage: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onManageParticipants: () -> Unit,
) {
    val title = chat.title?.takeIf { it.isNotBlank() }
        ?: chat.concert?.title
        ?: chatTypeLabel(chat.type)
    val openLabel = stringResource(R.string.a11y_open_chat, title)
    val renameLabel = stringResource(R.string.a11y_edit, title)
    val deleteLabel = stringResource(R.string.a11y_delete, title)
    val participantsLabel = stringResource(R.string.a11y_manage_participants, title)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClickLabel = openLabel, onClick = onOpen)
                    .padding(end = 8.dp),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(
                        chatTypeLabel(chat.type),
                        stringResource(R.string.chats_member_count, chat.members.size),
                        chat.unreadCount.takeIf { it > 0 }?.let {
                            stringResource(R.string.chats_unread, it)
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                chat.lastMessage?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    val preview = message.text.ifBlank {
                        stringResource(R.string.message_attachment_only)
                    }
                    Text(
                        text = stringResource(
                            R.string.chats_last_message_from,
                            message.sender.fullName,
                            preview,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } ?: Text(
                    text = stringResource(R.string.chats_no_messages),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                chat.updatedAt?.let { updatedAt ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ConcertFormatter.formatDateTime(updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (canManage) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.a11y_more_actions),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_rename)) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            },
                            modifier = Modifier.semantics { contentDescription = renameLabel },
                        )
                        if (chat.type == "GROUP") {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_participants)) },
                                onClick = {
                                    menuExpanded = false
                                    onManageParticipants()
                                },
                                modifier = Modifier.semantics { contentDescription = participantsLabel },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.chat_delete)) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                            modifier = Modifier.semantics { contentDescription = deleteLabel },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageResultCard(
    message: ChatMessage,
    onOpen: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(
                onClickLabel = stringResource(
                    R.string.a11y_open_chat,
                    message.sender.fullName,
                ),
                onClick = onOpen,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = message.sender.fullName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = ConcertFormatter.formatDateTime(message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CreateChatDialog(
    state: ChatListUiState,
    viewModel: ChatListViewModel,
) {
    AlertDialog(
        onDismissRequest = viewModel::hideCreateDialog,
        title = { Text(stringResource(R.string.chat_create_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    if (state.createType == "DIRECT") {
                        Button(
                            onClick = {},
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.chat_create_type_direct))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.setCreateType("DIRECT") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.chat_create_type_direct))
                        }
                    }
                    if (state.canCreateGroup) {
                        Spacer(Modifier.width(8.dp))
                        if (state.createType == "GROUP") {
                            Button(
                                onClick = {},
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.chat_create_type_group))
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.setCreateType("GROUP") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.chat_create_type_group))
                            }
                        }
                    }
                }
                if (!state.canCreateGroup) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.chat_group_restricted),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.createTitle,
                    onValueChange = viewModel::onCreateTitleChange,
                    label = { Text(stringResource(R.string.chat_create_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.createDescription,
                    onValueChange = viewModel::onCreateDescriptionChange,
                    label = { Text(stringResource(R.string.chat_create_description_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.createConcertId,
                    onValueChange = viewModel::onCreateConcertIdChange,
                    label = { Text(stringResource(R.string.chat_create_concert_id_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                if (state.createType == "DIRECT") {
                    OutlinedTextField(
                        value = state.peerQuery,
                        onValueChange = viewModel::onPeerQueryChange,
                        label = { Text(stringResource(R.string.chat_create_peer_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = state.peerQuery,
                        onValueChange = viewModel::onPeerQueryChange,
                        label = { Text(stringResource(R.string.chat_create_participants_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.participants.forEach { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.chat_create_user_added, user.fullName),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            val removeLabel = stringResource(
                                R.string.a11y_remove_participant,
                                user.fullName,
                            )
                            TextButton(
                                onClick = { viewModel.toggleParticipant(user) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = removeLabel },
                            ) {
                                Text(stringResource(R.string.manager_remove))
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = viewModel::searchUsers,
                    enabled = state.peerQuery.isNotBlank() && !state.isSearchingUsers,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_create_user_search))
                }
                if (state.isSearchingUsers) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                state.userSearchError?.let { ErrorBanner(error = it) }
                state.userSearchResults.forEach { user ->
                    val selectLabel = stringResource(R.string.a11y_select, user.fullName)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = user.fullName, style = MaterialTheme.typography.bodyMedium)
                            user.email?.let { email ->
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                if (state.createType == "DIRECT") {
                                    viewModel.selectPeer(user)
                                } else {
                                    viewModel.toggleParticipant(user)
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = selectLabel },
                        ) {
                            Text(stringResource(R.string.common_confirm))
                        }
                    }
                }
                if (!state.isSearchingUsers && state.userSearchResults.isEmpty() &&
                    state.userSearchError == null && state.peerQuery.isNotBlank() &&
                    state.selectedPeer == null && state.participants.isEmpty()
                ) {
                    Text(
                        text = stringResource(R.string.chat_create_user_not_found),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.createError?.let { ErrorBanner(error = it) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = viewModel::createChat,
                enabled = !state.isCreating,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.chat_create_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = viewModel::hideCreateDialog,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun ManageParticipantsDialog(
    state: ChatListUiState,
    viewModel: ChatListViewModel,
) {
    val chat = state.pendingParticipants ?: return
    val chatTitle = chat.title?.takeIf { it.isNotBlank() }
        ?: chat.concert?.title
        ?: chatTypeLabel(chat.type)
    AlertDialog(
        onDismissRequest = viewModel::dismissParticipants,
        title = {
            Text(stringResource(R.string.chat_participants_title, chatTitle))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = state.manageQuery,
                    onValueChange = viewModel::onManageParticipantQueryChange,
                    label = { Text(stringResource(R.string.chat_participants_search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = viewModel::searchManageUsers,
                    enabled = state.manageQuery.isNotBlank() && !state.isSearchingManageUsers,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.chat_create_user_search))
                }
                if (state.isSearchingManageUsers) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                state.manageUserSearchError?.let { ErrorBanner(error = it) }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.chat_participants_current),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (state.manageParticipants.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chat_participants_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.manageParticipants.forEach { user ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = user.fullName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        val removeLabel = stringResource(
                            R.string.a11y_remove_participant,
                            user.fullName,
                        )
                        TextButton(
                            onClick = { viewModel.toggleManageParticipant(user) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = removeLabel },
                        ) {
                            Text(stringResource(R.string.chat_participants_remove))
                        }
                    }
                }

                val found = state.manageSearchResults.filterNot { user ->
                    state.manageParticipants.any { it.id == user.id }
                }
                if (found.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.chat_participants_found),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    found.forEach { user ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.fullName, style = MaterialTheme.typography.bodyMedium)
                                user.email?.let { email ->
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val addLabel = stringResource(
                                R.string.a11y_add_participant,
                                user.fullName,
                            )
                            TextButton(
                                onClick = { viewModel.toggleManageParticipant(user) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = addLabel },
                            ) {
                                Text(stringResource(R.string.chat_participants_add))
                            }
                        }
                    }
                } else if (
                    state.manageSearchPerformed && !state.isSearchingManageUsers &&
                    state.manageUserSearchError == null
                ) {
                    Text(
                        text = stringResource(R.string.chat_create_user_not_found),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                state.manageError?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    ErrorBanner(error = error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = viewModel::confirmParticipants,
                enabled = state.canSaveParticipants,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = viewModel::dismissParticipants,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun chatTypeLabel(type: String): String = when (type) {
    "DIRECT", "PRIVATE" -> stringResource(R.string.chat_type_direct)
    "GROUP" -> stringResource(R.string.chat_type_group)
    else -> type
}

private const val NOTICE_DURATION_MS = 2_500L
