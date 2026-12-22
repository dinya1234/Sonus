package sonus.android.feature.manager.tickets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.FieldError
import sonus.android.feature.manager.components.ManagerScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.provider.OpenableColumns

@Composable
fun TicketImportScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: TicketImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fileError by remember { mutableStateOf(false) }
    var readingFile by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            readingFile = true
            fileError = false
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    val content = context.contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?.toString(Charsets.UTF_8)
                    name to content
                }.getOrNull()
            }
            readingFile = false
            val content = loaded?.second
            if (content == null) {
                fileError = true
            } else {
                viewModel.loadFile(loaded.first, content)
            }
        }
    }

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
            OutlinedButton(
                onClick = { filePicker.launch("*/*") },
                enabled = !readingFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (readingFile) {
                            R.string.manager_tickets_reading_file
                        } else {
                            R.string.manager_tickets_pick_file
                        },
                    ),
                )
            }
            if (fileError) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.manager_tickets_file_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            state.loadedFileName?.let { name ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.manager_tickets_file_loaded, name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
