package sonus.android.feature.concerts.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.error.UiError
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.core.ui.concertStatusLabel
import sonus.android.core.ui.employmentRoleLabel
import sonus.android.core.ui.employmentStatusLabel
import sonus.android.domain.model.Concert

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConcertDetailScreen(
    concertId: String,
    onBack: () -> Unit,
    onManage: (String) -> Unit,
    onScan: (String) -> Unit,
    onMerch: (String) -> Unit,
    onDashboard: (String) -> Unit,
    viewModel: ConcertDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.concert_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading && state.concert == null -> LoadingContent(Modifier.padding(padding))

            state.concert == null && state.error != null -> ErrorContent(
                error = state.error!!,
                onRetry = { viewModel.load(concertId) },
                modifier = Modifier.padding(padding),
            )

            state.concert != null -> ConcertDetails(
                concert = state.concert!!,
                myRole = state.myRole,
                myEmploymentId = state.myEmploymentId,
                myEmploymentStatus = state.myEmploymentStatus,
                canManage = state.canManage,
                canScan = state.canScan,
                canMerch = state.canMerch,
                error = state.error,
                onManage = { onManage(concertId) },
                onScan = { onScan(concertId) },
                onMerch = { onMerch(concertId) },
                onDashboard = { id -> onDashboard(id) },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun ConcertDetails(
    concert: Concert,
    myRole: String?,
    myEmploymentId: String?,
    myEmploymentStatus: String?,
    canManage: Boolean,
    canScan: Boolean,
    canMerch: Boolean,
    error: UiError?,
    onManage: () -> Unit,
    onScan: () -> Unit,
    onMerch: () -> Unit,
    onDashboard: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (error != null) {
            ErrorBanner(error = error)
            Spacer(Modifier.height(12.dp))
        }

        Text(
            text = concert.title,
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = concertStatusLabel(concert.status),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        if (canManage) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onManage,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.manager_open))
            }
        }

        if (canScan) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.scanner_open))
            }
        }

        if (canMerch) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onMerch,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.merch_open))
            }
        }

        if (myEmploymentId != null) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onDashboard(myEmploymentId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.dashboard_open))
            }
        }

        Spacer(Modifier.height(16.dp))
        DetailRow(
            label = stringResource(R.string.concert_detail_datetime),
            value = ConcertFormatter.formatDateTime(concert.startsAt),
        )
        DetailRow(
            label = stringResource(R.string.concert_detail_place),
            value = stringResource(R.string.concert_place, concert.city, concert.venue),
        )

        if (!myRole.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.concert_detail_my_role))
            Text(
                text = stringResource(
                    R.string.concert_detail_role_value,
                    employmentRoleLabel(myRole),
                    myEmploymentStatus?.let { employmentStatusLabel(it) }.orEmpty(),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        if (!concert.pinnedText.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.concert_detail_pinned))
            Text(concert.pinnedText, style = MaterialTheme.typography.bodyMedium)
        }

        if (!concert.description.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.concert_detail_description))
            Text(concert.description, style = MaterialTheme.typography.bodyMedium)
        }

        if (!concert.contacts.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.concert_detail_contacts))
            Text(concert.contacts, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
    Spacer(Modifier.height(8.dp))
}
