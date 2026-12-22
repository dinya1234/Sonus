package sonus.android.feature.scan

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.FieldError
import sonus.android.core.ui.components.LoadingContent
import sonus.android.feature.manager.components.ChoiceRow
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun ScannerScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var cameraVisible by remember { mutableStateOf(false) }

    val requestCamera = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraVisible = true
        } else {
            viewModel.onCameraDenied()
        }
    }

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    ManagerScaffold(
        title = stringResource(R.string.scanner_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { viewModel.refresh() },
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
            state.isLoading && state.stats == null &&
                state.accessEntries.isEmpty() && state.timing.isEmpty() ->
                LoadingContent(Modifier.padding(padding))

            state.error != null && state.stats == null &&
                state.accessEntries.isEmpty() && state.timing.isEmpty() -> ErrorContent(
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
                    Text(
                        text = state.message!!.asString(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    stringResource(R.string.manager_stats_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                val stats = state.stats
                if (stats == null) {
                    Text(stringResource(R.string.common_loading))
                } else {
                    StatLine(
                        label = stringResource(R.string.manager_stats_tickets),
                        value = stringResource(
                            R.string.manager_stats_value,
                            stats.ticketsScanned,
                            stats.ticketsTotal,
                            stats.ticketsRemaining,
                        ),
                    )
                    StatLine(
                        label = stringResource(R.string.manager_stats_access),
                        value = stringResource(
                            R.string.manager_stats_value,
                            stats.accessListChecked,
                            stats.accessListTotal,
                            stats.accessListRemaining,
                        ),
                    )
                }

                Spacer(Modifier.height(20.dp))
                ChoiceRow(
                    label = stringResource(R.string.scanner_title),
                    options = listOf(
                        ScannerViewModel.MODE_TICKETS to stringResource(R.string.scanner_mode_tickets),
                        ScannerViewModel.MODE_ACCESS to stringResource(R.string.scanner_mode_access),
                        ScannerViewModel.MODE_TIMING to stringResource(R.string.scanner_mode_timing),
                    ),
                    selectedValue = state.mode,
                    onSelect = viewModel::onModeChange,
                )
                Spacer(Modifier.height(16.dp))

                when (state.mode) {
                    ScannerViewModel.MODE_ACCESS -> AccessMode(state, viewModel)
                    ScannerViewModel.MODE_TIMING -> TimingMode(state)
                    else -> TicketsMode(state, viewModel) {
                        requestCamera.launch(Manifest.permission.CAMERA)
                    }
                }
            }
        }
    }

    if (cameraVisible) {
        Dialog(
            onDismissRequest = {
                viewModel.dismissCameraOverlay()
                cameraVisible = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize()) {
                val overlay = state.cameraOverlay
                var scanEnabled by remember { mutableStateOf(true) }
                LaunchedEffect(overlay, state.isChecking) {
                    if (overlay != null || state.isChecking) {
                        scanEnabled = false
                    } else {
                        kotlinx.coroutines.delay(SCAN_RESUME_DELAY_MS)
                        scanEnabled = true
                    }
                }
                QrCameraPreview(
                    onCode = { code -> viewModel.onQrScanned(code) },
                    onError = {
                        viewModel.onCameraError()
                        viewModel.dismissCameraOverlay()
                        cameraVisible = false
                    },
                    enabled = scanEnabled && overlay == null && !state.isChecking,
                )
                IconButton(
                    onClick = {
                        viewModel.dismissCameraOverlay()
                        cameraVisible = false
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.common_cancel),
                    )
                }

                if (overlay != null) {
                    CameraScanOverlayCard(
                        overlay = overlay,
                        onDismiss = { viewModel.dismissCameraOverlay() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                    )
                }
            }
        }
    }
}

private const val SCAN_RESUME_DELAY_MS = 2_000L

@Composable
private fun TicketsMode(
    state: ScannerUiState,
    viewModel: ScannerViewModel,
    onCamera: () -> Unit,
) {
    OutlinedTextField(
        value = state.code,
        onValueChange = viewModel::onCodeChange,
        label = { Text(stringResource(R.string.scanner_code)) },
        singleLine = true,
        isError = state.codeError != null,
        modifier = Modifier.fillMaxWidth(),
    )
    FieldError(state.codeError)
    Spacer(Modifier.height(12.dp))
    Row {
        Button(
            onClick = viewModel::verify,
            enabled = !state.isChecking,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.scanner_verify))
        }
        Spacer(Modifier.padding(8.dp))
        OutlinedButton(
            onClick = onCamera,
            enabled = !state.isChecking,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.scanner_camera))
        }
    }

    state.lastScan?.let { scan ->
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    stringResource(R.string.scanner_ticket_number, scan.number),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(
                        if (scan.used) R.string.scanner_ticket_used else R.string.scanner_ticket_accepted,
                    ),
                    color = if (scan.used) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                scan.usedAt?.let {
                    Text(
                        stringResource(R.string.scanner_ticket_used_at, ConcertFormatter.formatDateTime(it)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                scan.scannedBy?.let {
                    Text(
                        stringResource(R.string.scanner_scanned_by, it.fullName),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessMode(state: ScannerUiState, viewModel: ScannerViewModel) {
    if (state.accessEntries.isEmpty()) {
        Text(stringResource(R.string.scanner_access_empty))
        return
    }
    state.accessEntries.forEach { entry ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(entry.fullName, style = MaterialTheme.typography.titleSmall)
                entry.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text(
                    stringResource(
                        if (entry.used) R.string.manager_access_used else R.string.manager_access_not_used,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                entry.checkedBy?.let {
                    Text(
                        stringResource(R.string.scanner_checked_by, it.fullName),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.checkEntry(entry.id) },
                    enabled = !entry.used && !state.isChecking,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.scanner_check))
                }
            }
        }
    }
}

@Composable
private fun TimingMode(state: ScannerUiState) {
    Text(
        stringResource(R.string.scanner_doors_open_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    if (state.timing.isEmpty()) {
        Text(stringResource(R.string.scanner_timing_empty))
        return
    }
    state.timing.forEach { entry ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                entry.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text(
                    ConcertFormatter.formatDateTime(entry.startsAt),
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
                    stringResource(R.string.manager_timing_meta, entry.type, entry.sortOrder),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun CameraScanOverlayCard(
    overlay: CameraScanOverlay,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scan = overlay.result
    val alreadyUsed = scan?.used == true ||
        overlay.error?.code == ScannerViewModel.CODE_TICKET_ALREADY_USED
    val isSuccess = scan != null && !scan.used
    val containerColor = when {
        isSuccess -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when {
        isSuccess -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(
                    when {
                        isSuccess -> R.string.scanner_ticket_accepted
                        alreadyUsed -> R.string.scanner_ticket_used
                        else -> R.string.scanner_ticket_error
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.scanner_ticket_number,
                    scan?.number ?: overlay.code,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
            Text(
                text = stringResource(R.string.scanner_ticket_code, overlay.code),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
            if (scan == null && overlay.error?.message != null && !alreadyUsed) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = overlay.error.message.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                )
            }
            val scannedAt = scan?.usedAt ?: overlay.scannedAt
            if (!scannedAt.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.scanner_ticket_scanned_at,
                        ConcertFormatter.formatDateTime(scannedAt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                )
            }
            if (scan?.scannedBy != null) {
                Text(
                    text = stringResource(R.string.scanner_scanned_by, scan.scannedBy.fullName),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.scanner_next))
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
