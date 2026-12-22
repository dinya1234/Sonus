package sonus.android.feature.manager.hub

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import sonus.android.feature.manager.components.ChoiceRow
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun ConcertManageHubScreen(
    concertId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onStaff: (String) -> Unit,
    onAccess: (String) -> Unit,
    onTiming: (String) -> Unit,
    onTickets: (String) -> Unit,
    onTestTicket: (String) -> Unit,
    onScan: (String) -> Unit,
    onMerch: (String) -> Unit,
    onRider: (String) -> Unit,
    onDocuments: (String) -> Unit,
    viewModel: ConcertManageViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }
    ManagerScaffold(
        title = stringResource(R.string.manager_hub_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { viewModel.load(concertId) },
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
            state.isLoading && state.concert == null -> LoadingContent(Modifier.padding(padding))

            state.concert == null && state.error != null -> ErrorContent(
                error = state.error!!,
                onRetry = { viewModel.load(concertId) },
                modifier = Modifier.padding(padding),
            )

            state.concert != null -> {
                val concert = state.concert!!
                Column(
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

                    Text(concert.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.concert_place,
                            concert.city,
                            concert.venue,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = ConcertFormatter.formatDateTime(concert.startsAt),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(
                            R.string.manager_current_status,
                            concertStatusLabel(concert.status),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Spacer(Modifier.height(20.dp))
                    SectionTitle(stringResource(R.string.manager_stats_title))
                    val stats = state.stats
                    if (stats == null) {
                        Text(stringResource(R.string.common_loading))
                    } else {
                        StatRow(
                            stringResource(R.string.manager_stats_tickets),
                            stringResource(
                                R.string.manager_stats_value,
                                stats.ticketsScanned,
                                stats.ticketsTotal,
                                stats.ticketsRemaining,
                            ),
                        )
                        StatRow(
                            stringResource(R.string.manager_stats_access),
                            stringResource(
                                R.string.manager_stats_value,
                                stats.accessListChecked,
                                stats.accessListTotal,
                                stats.accessListRemaining,
                            ),
                        )
                    }

                    if (state.availableStatuses.isNotEmpty()) {
                        Spacer(Modifier.height(20.dp))
                        ChoiceRow(
                            label = stringResource(R.string.manager_status_action),
                            options = state.availableStatuses.map { it to concertStatusLabel(it) },
                            selectedValue = null,
                            onSelect = { viewModel.changeStatus(concertId, it) },
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    SectionTitle(stringResource(R.string.concert_detail_pinned))
                    OutlinedTextField(
                        value = state.pinnedText,
                        onValueChange = viewModel::onPinnedTextChange,
                        label = { Text(stringResource(R.string.manager_field_pinned)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.contacts,
                        onValueChange = viewModel::onContactsChange,
                        label = { Text(stringResource(R.string.manager_field_contacts)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.savePinned(concertId) },
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.manager_save))
                    }

                    Spacer(Modifier.height(24.dp))
                    SectionTitle(stringResource(R.string.manager_sections))
                    NavButton(stringResource(R.string.manager_concert_edit)) { onEdit(concertId) }
                    NavButton(stringResource(R.string.manager_staff_title)) { onStaff(concertId) }
                    NavButton(stringResource(R.string.manager_access_title)) { onAccess(concertId) }
                    NavButton(stringResource(R.string.manager_timing_title)) { onTiming(concertId) }
                    NavButton(stringResource(R.string.manager_tickets_title)) { onTickets(concertId) }
                    NavButton(stringResource(R.string.test_ticket_open)) { onTestTicket(concertId) }
                    NavButton(stringResource(R.string.scanner_open)) { onScan(concertId) }
                    NavButton(stringResource(R.string.merch_open)) { onMerch(concertId) }
                    NavButton(stringResource(R.string.rider_open)) { onRider(concertId) }
                    NavButton(stringResource(R.string.documents_open)) { onDocuments(concertId) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun NavButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(text)
    }
    Spacer(Modifier.height(8.dp))
}
