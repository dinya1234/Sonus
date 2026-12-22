package sonus.android.feature.manager.access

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
fun AccessScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: AccessListViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    ManagerScaffold(
        title = stringResource(R.string.manager_access_title),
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
                            R.string.manager_access_add
                        } else {
                            R.string.manager_access_edit
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.fullName,
                    onValueChange = viewModel::onFullNameChange,
                    label = { Text(stringResource(R.string.manager_access_full_name)) },
                    singleLine = true,
                    isError = state.fullNameError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.fullNameError)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = { Text(stringResource(R.string.manager_access_phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::onNoteChange,
                    label = { Text(stringResource(R.string.manager_access_note)) },
                    minLines = 2,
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
                    stringResource(R.string.manager_access_list),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (state.entries.isEmpty()) {
                    Text(stringResource(R.string.manager_access_empty))
                }
                state.entries.forEach { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            val editLabel = stringResource(R.string.a11y_edit, entry.fullName)
                            val deleteLabel = stringResource(R.string.a11y_delete, entry.fullName)
                            Text(entry.fullName, style = MaterialTheme.typography.titleSmall)
                            entry.phone?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            entry.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text(
                                text = stringResource(
                                    if (entry.used) R.string.manager_access_used else R.string.manager_access_not_used,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.used) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            entry.usedAt?.let {
                                Text(
                                    ConcertFormatter.formatDateTime(it),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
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
