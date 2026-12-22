package sonus.android.feature.dashboard

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import sonus.android.core.ui.components.EmptyContent
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.core.ui.concertStatusLabel
import sonus.android.core.ui.employmentRoleLabel
import sonus.android.core.ui.employmentStatusLabel
import sonus.android.core.ui.riderStatusLabel
import sonus.android.domain.model.DashboardCounts
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun DashboardScreen(
    employmentId: String,
    onBack: () -> Unit,
    onGuide: (String) -> Unit,
    onRider: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(employmentId) {
        viewModel.load(employmentId)
    }

    ManagerScaffold(
        title = stringResource(R.string.dashboard_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = viewModel::refresh,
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
            state.isLoading && state.dashboard == null -> LoadingContent(Modifier.padding(padding))

            state.dashboard == null && state.error != null -> ErrorContent(
                error = state.error!!,
                onRetry = { viewModel.load(employmentId) },
                modifier = Modifier.padding(padding),
            )

            state.dashboard != null -> DashboardContent(
                dashboard = state.dashboard!!,
                onGuide = { onGuide(employmentId) },
                onRider = { onRider(state.dashboard!!.concert.id) },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun DashboardContent(
    dashboard: EmploymentDashboard,
    onGuide: () -> Unit,
    onRider: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(dashboard.concert.title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.concert_place, dashboard.concert.city, dashboard.concert.venue),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            ConcertFormatter.formatDateTime(dashboard.concert.startsAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.dashboard_role, employmentRoleLabel(dashboard.role)),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.dashboard_status, employmentStatusLabel(dashboard.status)),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.dashboard_concert_status, concertStatusLabel(dashboard.concert.status)),
            style = MaterialTheme.typography.bodyMedium,
        )

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onGuide,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.dashboard_guide_open))
        }

        dashboard.concert.pinnedText?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.dashboard_pinned), style = MaterialTheme.typography.titleMedium)
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        dashboard.concert.contacts?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.dashboard_contacts), style = MaterialTheme.typography.titleMedium)
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(16.dp))
        val sections = buildList {
            dashboard.tickets?.let {
                add(stringResource(R.string.dashboard_tickets) to it)
            }
            dashboard.accessList?.let {
                add(stringResource(R.string.dashboard_access) to it)
            }
        }
        if (sections.isEmpty() && dashboard.merch == null && dashboard.rider == null) {
            EmptyContent(stringResource(R.string.dashboard_empty))
            return
        }
        sections.forEach { (label, counts) ->
            CountCard(label, stringResource(R.string.dashboard_counts, counts.total, counts.done, counts.remaining))
        }
        dashboard.merch?.let { merch ->
            CountCard(
                stringResource(R.string.dashboard_merch),
                stringResource(
                    R.string.dashboard_merch_counts,
                    merch.itemsTotal,
                    merch.itemsSold,
                    merch.revenue,
                ),
            )
        }
        dashboard.rider?.let { rider ->
            val line = if (rider.exists) {
                stringResource(
                    R.string.dashboard_rider_counts,
                    rider.itemsTotal,
                    rider.itemsPurchased,
                    rider.itemsRemaining,
                ) + "\n" + stringResource(R.string.rider_status, riderStatusLabel(rider.status.orEmpty()))
            } else {
                stringResource(R.string.dashboard_rider_missing)
            }
            CountCard(stringResource(R.string.dashboard_rider), line)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRider,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.dashboard_rider_open))
            }
        }
    }
}

@Composable
private fun CountCard(label: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
