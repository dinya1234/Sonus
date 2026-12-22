package sonus.android.feature.guide

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import sonus.android.core.ui.employmentRoleLabel
import sonus.android.domain.model.EmploymentGuide
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun GuideScreen(
    employmentId: String,
    onBack: () -> Unit,
    viewModel: GuideViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(employmentId) {
        viewModel.load(employmentId)
    }

    ManagerScaffold(
        title = stringResource(R.string.guide_title),
        onBack = onBack,
    ) { padding ->
        when {
            state.isLoading && state.guide == null -> LoadingContent(Modifier.padding(padding))

            state.guide == null && state.error != null -> ErrorContent(
                error = state.error!!,
                onRetry = { viewModel.load(employmentId) },
                modifier = Modifier.padding(padding),
            )

            state.guide != null -> GuideContent(state.guide!!, Modifier.padding(padding))
        }
    }
}

@Composable
private fun GuideContent(guide: EmploymentGuide, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(guide.title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.guide_role, employmentRoleLabel(guide.role)),
            style = MaterialTheme.typography.bodyMedium,
        )
        guide.updatedAt?.let {
            Text(
                stringResource(R.string.guide_updated, ConcertFormatter.formatDateTime(it)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        if (guide.content.isBlank()) {
            EmptyContent(stringResource(R.string.guide_empty))
        } else {
            Text(guide.content, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
