package sonus.android.feature.manager.timing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.FieldError
import sonus.android.core.ui.components.LoadingContent
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun TimingScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: TimingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    ManagerScaffold(
        title = stringResource(R.string.manager_timing_title),
        onBack = onBack,
    ) { padding ->
        when {
            state.isLoading && state.entries.isEmpty() -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.entries.isEmpty() -> ErrorContent(
                error = state.error!!,
                onRetry = { viewModel.load(concertId) },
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
                    Text(state.message!!.asString(), color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    stringResource(
                        if (state.editingId == null) {
                            R.string.manager_timing_add
                        } else {
                            R.string.manager_timing_edit
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text(stringResource(R.string.manager_timing_title_field)) },
                    singleLine = true,
                    isError = state.titleError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.titleError)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::onDescriptionChange,
                    label = { Text(stringResource(R.string.manager_field_description)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.type,
                    onValueChange = viewModel::onTypeChange,
                    label = { Text(stringResource(R.string.manager_timing_type)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.startsAt,
                    onValueChange = viewModel::onStartsAtChange,
                    label = { Text(stringResource(R.string.manager_timing_starts_at)) },
                    placeholder = { Text(stringResource(R.string.manager_iso_hint)) },
                    singleLine = true,
                    isError = state.startsAtError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.startsAtError)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.endsAt,
                    onValueChange = viewModel::onEndsAtChange,
                    label = { Text(stringResource(R.string.manager_timing_ends_at)) },
                    placeholder = { Text(stringResource(R.string.manager_iso_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.sortOrder,
                    onValueChange = viewModel::onSortOrderChange,
                    label = { Text(stringResource(R.string.manager_timing_sort_order)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(
                        onClick = { viewModel.save(concertId) },
                        enabled = !state.isSaving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.manager_save))
                    }
                    Spacer(Modifier.padding(8.dp))
                    OutlinedButton(
                        onClick = viewModel::clearForm,
                        enabled = state.editingId != null,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }

                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.manager_timing_list),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (state.entries.isEmpty()) {
                    Text(stringResource(R.string.manager_timing_empty))
                }
                state.entries.forEach { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            val editLabel = stringResource(R.string.a11y_edit, entry.title)
                            val deleteLabel = stringResource(R.string.a11y_delete, entry.title)
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            entry.description?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = ConcertFormatter.formatDateTime(entry.startsAt),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            entry.endsAt?.let {
                                Text(
                                    stringResource(
                                        R.string.manager_timing_ends_value,
                                        ConcertFormatter.formatDateTime(it),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.manager_timing_meta,
                                    entry.type,
                                    entry.sortOrder,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row {
                                OutlinedButton(
                                    onClick = { viewModel.startEdit(entry) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = editLabel },
                                ) {
                                    Text(stringResource(R.string.manager_edit))
                                }
                                Spacer(Modifier.padding(8.dp))
                                OutlinedButton(
                                    onClick = { viewModel.delete(concertId, entry.id) },
                                    enabled = !state.isSaving,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics { contentDescription = deleteLabel },
                                ) {
                                    Text(stringResource(R.string.manager_remove))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
