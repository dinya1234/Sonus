package sonus.android.feature.admin.concerts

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import sonus.android.core.ui.concertStatusLabel
import sonus.android.domain.model.Concert
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun AdminConcertsScreen(
    onBack: () -> Unit,
    onOpenConcert: (String) -> Unit,
    onCreateConcert: () -> Unit,
    viewModel: AdminConcertsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onScreenShown()
    }

    ManagerScaffold(
        title = stringResource(R.string.admin_concerts_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = onCreateConcert) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.manager_concert_new),
                )
            }
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.common_refresh),
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading && state.concerts.isEmpty() -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.concerts.isEmpty() -> ErrorContent(
                error = state.error!!,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(padding),
            )

            state.concerts.isEmpty() && !state.isLoading && state.error == null -> Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.admin_concerts_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onCreateConcert,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.manager_concert_new))
                }
            }

            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = stringResource(
                            R.string.admin_users_count,
                            state.totalElements,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                state.message?.let { message ->
                    item {
                        Text(
                            text = message.asString(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                state.actionError?.let { error ->
                    item { ErrorBanner(error = error) }
                }

                items(state.concerts, key = { it.id }) { concert ->
                    AdminConcertCard(
                        concert = concert,
                        deleteEnabled = !state.isDeleting,
                        onOpen = { onOpenConcert(concert.id) },
                        onDelete = { viewModel.requestDelete(concert) },
                    )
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
                    } else if (state.concerts.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.admin_concerts_all_loaded),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    state.pendingDelete?.let { concert ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            title = { Text(stringResource(R.string.admin_concerts_delete_title)) },
            text = {
                Text(
                    stringResource(R.string.admin_concerts_delete_message, concert.title),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    enabled = !state.isDeleting,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.admin_concerts_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun AdminConcertCard(
    concert: Concert,
    deleteEnabled: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val openLabel = stringResource(R.string.admin_concerts_open_concert)
    val deleteLabel = stringResource(R.string.a11y_delete, concert.title)
    Card(modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = openLabel, onClick = onOpen),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = concert.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusChip(concert.status)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = ConcertFormatter.formatDateTime(concert.startsAt),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.concert_place, concert.city, concert.venue),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!concert.pinnedText.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = concert.pinnedText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onDelete,
                enabled = deleteEnabled,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = deleteLabel },
            ) {
                Text(stringResource(R.string.admin_concerts_delete))
            }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = concertStatusLabel(status),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
