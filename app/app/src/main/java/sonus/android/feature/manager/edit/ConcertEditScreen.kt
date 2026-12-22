package sonus.android.feature.manager.edit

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
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.FieldError
import sonus.android.core.ui.components.LoadingContent
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun ConcertEditScreen(
    concertId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: ConcertEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }
    LaunchedEffect(state.savedConcertId) {
        state.savedConcertId?.let(onSaved)
    }

    ManagerScaffold(
        title = stringResource(
            if (concertId == null) R.string.manager_concert_new else R.string.manager_concert_edit,
        ),
        onBack = onBack,
    ) { padding ->
        when {
            state.isLoading -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.concertId != null -> ErrorContent(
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
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text(stringResource(R.string.manager_field_title)) },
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
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.city,
                    onValueChange = viewModel::onCityChange,
                    label = { Text(stringResource(R.string.manager_field_city)) },
                    singleLine = true,
                    isError = state.cityError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.cityError)

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.venue,
                    onValueChange = viewModel::onVenueChange,
                    label = { Text(stringResource(R.string.manager_field_venue)) },
                    singleLine = true,
                    isError = state.venueError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.venueError)

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.startsAt,
                    onValueChange = viewModel::onStartsAtChange,
                    label = { Text(stringResource(R.string.manager_field_starts_at)) },
                    placeholder = { Text(stringResource(R.string.manager_iso_hint)) },
                    singleLine = true,
                    isError = state.startsAtError != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                FieldError(state.startsAtError)
                Text(
                    text = stringResource(R.string.manager_iso_hint_full),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(16.dp))
                ErrorBanner(error = state.saveError)
                if (state.saveError != null) Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::save,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.manager_save))
                }
            }
        }
    }
}
