package sonus.android.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.FieldError
import sonus.android.feature.manager.components.ManagerScaffold
import kotlinx.coroutines.delay

@Composable
fun ProfileEditScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) viewModel.uploadAvatar(uri.toString())
    }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            delay(MESSAGE_DURATION_MS)
            viewModel.consumeSaved()
        }
    }

    ManagerScaffold(
        title = stringResource(R.string.profile_edit_screen_title),
        onBack = onBack,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(
                    avatarUrl = state.avatarUrl,
                    user = state.profile,
                    size = 84.dp,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { imagePicker.launch("image/*") },
                        enabled = !state.isUploadingAvatar,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            stringResource(
                                if (state.isUploadingAvatar) {
                                    R.string.profile_avatar_uploading
                                } else {
                                    R.string.profile_avatar_upload
                                },
                            ),
                        )
                    }
                    if (state.avatarUrl != null) {
                        TextButton(
                            onClick = viewModel::deleteAvatar,
                            enabled = !state.isUploadingAvatar,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.profile_avatar_delete))
                        }
                    }
                }
            }
            if (state.isUploadingAvatar) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.profile_avatar_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ErrorBanner(error = state.avatarError)

            Spacer(Modifier.height(20.dp))
            Divider()
            Spacer(Modifier.height(16.dp))

            ErrorBanner(error = state.error)
            if (state.error != null) Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.profile_edit_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            OutlinedTextField(
                value = state.firstName,
                onValueChange = viewModel::onFirstNameChange,
                label = { Text(stringResource(R.string.auth_first_name)) },
                singleLine = true,
                isError = state.firstNameError != null,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldError(state.firstNameError)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.lastName,
                onValueChange = viewModel::onLastNameChange,
                label = { Text(stringResource(R.string.auth_last_name)) },
                singleLine = true,
                isError = state.lastNameError != null,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldError(state.lastNameError)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = { Text(stringResource(R.string.auth_phone)) },
                singleLine = true,
                isError = state.phoneError != null,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldError(state.phoneError)

            Spacer(Modifier.height(12.dp))
            ErrorBanner(error = state.saveError)
            if (state.saveError != null) Spacer(Modifier.height(12.dp))
            Button(
                onClick = viewModel::save,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (state.isSaving) R.string.profile_saving else R.string.profile_save,
                    ),
                )
            }
            if (state.saved) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.profile_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private const val MESSAGE_DURATION_MS = 3000L
