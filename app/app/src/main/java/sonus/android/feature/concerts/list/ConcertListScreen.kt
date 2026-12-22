package sonus.android.feature.concerts.list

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import sonus.android.core.ui.components.EmptyContent
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.core.ui.components.PullToRefreshBox
import sonus.android.core.ui.concertStatusLabel
import sonus.android.domain.model.Concert

@Composable
fun ConcertListScreen(
    onOpenConcert: (String) -> Unit,
    canCreateConcert: Boolean,
    onCreateConcert: () -> Unit,
    viewModel: ConcertListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.onScreenShown()
    }

    when {
        state.isLoading && state.concerts.isEmpty() -> LoadingContent()

        state.error != null && state.concerts.isEmpty() -> ErrorContent(
            error = state.error!!,
            onRetry = viewModel::retry,
        )

        state.concerts.isEmpty() && !state.isLoading && state.error == null -> Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            if (canCreateConcert) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.concerts_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = onCreateConcert,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.manager_concert_new))
                    }
                }
            }
            EmptyContent(
                text = stringResource(R.string.concerts_empty),
                modifier = Modifier.weight(1f),
            )
        }

        else -> PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            canPull = {
                listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.concerts_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = viewModel::refresh,
                            enabled = !state.isRefreshing,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.common_refresh),
                            )
                        }
                        if (canCreateConcert) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onCreateConcert,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.manager_concert_new))
                            }
                        }
                    }
                }

                state.error?.let { error ->
                    item { ErrorBanner(error = error) }
                }

                items(state.concerts, key = { it.id }) { concert ->
                    ConcertCard(
                        concert = concert,
                        onClick = { onOpenConcert(concert.id) },
                    )
                }

                if (state.loadMoreError != null) {
                    item {
                        ErrorContent(
                            error = state.loadMoreError!!,
                            onRetry = viewModel::loadMore,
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

                if (!state.hasNext && state.concerts.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.concerts_all_loaded),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConcertCard(
    concert: Concert,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .clickable(
                onClickLabel = stringResource(R.string.concerts_open),
                onClick = onClick,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
