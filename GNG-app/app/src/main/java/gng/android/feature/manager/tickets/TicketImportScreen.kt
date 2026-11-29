package gng.android.feature.manager.tickets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gng.android.R
import gng.android.core.ui.components.ErrorBanner
import gng.android.core.ui.components.FieldError
import gng.android.feature.manager.components.ManagerScaffold

@Composable
fun TicketImportScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: TicketImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ManagerScaffold(
        title = stringResource(R.string.manager_tickets_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                stringResource(R.string.manager_tickets_description),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.manager_tickets_example),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.rawJson,
                onValueChange = viewModel::onJsonChange,
                label = { Text(stringResource(R.string.manager_tickets_json)) },
                minLines = 6,
                isError = state.parseError != null,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldError(state.parseError)

            Spacer(Modifier.height(16.dp))
            ErrorBanner(error = state.error)
            if (state.error != null) Spacer(Modifier.height(12.dp))
            Button(
                onClick = { viewModel.import(concertId) },
                enabled = !state.isImporting && state.rawJson.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.manager_tickets_import))
            }

            state.result?.let { result ->
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(
                        R.string.manager_tickets_result,
                        result.imported,
                        result.skipped,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
