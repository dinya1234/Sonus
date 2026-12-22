package sonus.android.feature.admin.chats

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatSummary
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun AdminChatsScreen(
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    viewModel: AdminChatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasItems = when (state.mode) {
        AdminChatSearchMode.CHATS -> state.chats.isNotEmpty()
        AdminChatSearchMode.MESSAGES -> state.messages.isNotEmpty()
    }

    ManagerScaffold(
        title = stringResource(R.string.admin_chats_title),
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
            state.isLoading && !hasItems -> LoadingContent(Modifier.padding(padding))

            state.error != null && !hasItems -> ErrorContent(
                error = state.error!!,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SearchControls(state = state, viewModel = viewModel)
                }

                state.error?.let { error ->
                    item { ErrorBanner(error = error) }
                }

                when (state.mode) {
                    AdminChatSearchMode.CHATS -> {
                        items(state.chats, key = { it.id }) { chat ->
                            AdminChatCard(chat = chat, onClick = { onOpenChat(chat.id) })
                        }
                    }

                    AdminChatSearchMode.MESSAGES -> {
                        items(state.messages, key = { it.id }) { message ->
                            AdminMessageResultCard(
                                message = message,
                                onClick = { onOpenChat(message.chatId) },
                            )
                        }
                    }
                }

                if (!hasItems && !state.isLoading && state.error == null) {
                    item {
                        Text(
                            text = stringResource(R.string.admin_chats_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp),
                        )
                    }
                }

                if (state.loadMoreError != null) {
                    item {
                        ErrorContent(
                            error = state.loadMoreError!!,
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

                if (hasItems) {
                    item {
                        if (state.hasNext) {
                            OutlinedButton(
                                onClick = viewModel::loadMore,
                                enabled = state.canLoadMore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.common_load_more))
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.admin_chats_all_loaded),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchControls(
    state: AdminChatsUiState,
    viewModel: AdminChatsViewModel,
) {
    Column {
        Text(
            text = stringResource(R.string.admin_chats_readonly),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            label = { Text(stringResource(R.string.admin_chats_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { viewModel.selectMode(AdminChatSearchMode.CHATS) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.admin_chats_search_chats))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = { viewModel.selectMode(AdminChatSearchMode.MESSAGES) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.admin_chats_search_messages))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { viewModel.search(state.mode) },
                enabled = !state.isLoading,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.admin_chats_search))
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = viewModel::clearSearch,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.admin_messages_clear_search))
            }
        }
    }
}

@Composable
private fun AdminChatCard(
    chat: ChatSummary,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(
                onClickLabel = stringResource(R.string.admin_chats_open_chat),
                onClick = onClick,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = chat.title?.takeIf { it.isNotBlank() }
                    ?: chat.concert?.title
                    ?: chatTypeLabel(chat.type),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOfNotNull(
                    chatTypeLabel(chat.type),
                    stringResource(R.string.admin_chat_members, chat.members.size),
                    stringResource(R.string.admin_chat_unread, chat.unreadCount),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            chat.lastMessage?.let { message ->
                Text(
                    text = stringResource(R.string.admin_chat_last_message, message.text),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } ?: Text(
                text = stringResource(R.string.admin_chat_no_messages),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            chat.updatedAt?.let { updatedAt ->
                Text(
                    text = ConcertFormatter.formatDateTime(updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AdminMessageResultCard(
    message: ChatMessage,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(
                onClickLabel = stringResource(R.string.admin_chats_message_open),
                onClick = onClick,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.admin_message_sender, message.sender.fullName),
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
private fun chatTypeLabel(type: String): String = when (type) {
    "DIRECT" -> stringResource(R.string.chat_type_direct)
    "GROUP" -> stringResource(R.string.chat_type_group)
    else -> type
}
