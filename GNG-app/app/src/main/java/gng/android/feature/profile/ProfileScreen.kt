package gng.android.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import gng.android.BuildConfig
import gng.android.R
import gng.android.core.ui.ConcertFormatter
import gng.android.core.ui.components.ErrorBanner
import gng.android.core.ui.components.FieldError
import gng.android.core.ui.employmentRoleLabel
import gng.android.core.ui.employmentStatusLabel
import gng.android.domain.model.Employment
import gng.android.domain.model.User
import kotlinx.coroutines.delay

@Composable
fun ProfileScreen(
    user: User?,
    onLogoutClick: () -> Unit,
    onEmploymentClick: (String) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) {
            delay(MESSAGE_DURATION_MS)
            viewModel.consumeSaved()
        }
    }

    val displayedUser = state.profile ?: user
    var selectedJobFile by remember { mutableStateOf<JobFile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatarUrl = state.avatarUrl, user = displayedUser)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = displayedUser?.let { it.fullName.ifBlank { it.email } }.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = displayedUser?.email.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = displayedUser?.phone?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.profile_no_phone),
            style = MaterialTheme.typography.bodyLarge,
        )

        if (displayedUser != null &&
            (displayedUser.isAdmin || displayedUser.isManager || displayedUser.isBlocked)
        ) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (displayedUser.isAdmin) {
                    FlagChip(stringResource(R.string.profile_admin_chip))
                }
                if (displayedUser.isManager) {
                    FlagChip(stringResource(R.string.profile_manager_chip))
                }
                if (displayedUser.isBlocked) {
                    FlagChip(stringResource(R.string.profile_blocked_chip))
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Divider()
        Spacer(Modifier.height(16.dp))

        ErrorBanner(error = state.error)
        if (state.error != null) Spacer(Modifier.height(12.dp))

        SectionTitle(stringResource(R.string.profile_edit_title))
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
                )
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

        Spacer(Modifier.height(20.dp))
        Divider()
        Spacer(Modifier.height(16.dp))

        SectionTitle(stringResource(R.string.profile_employments_title))
        val loadingLabel = stringResource(R.string.common_loading)
        when {
            state.isLoading && state.employments.isEmpty() -> CircularProgressIndicator(
                modifier = Modifier.semantics { contentDescription = loadingLabel },
            )
            state.employments.isEmpty() -> Text(
                text = stringResource(R.string.profile_employments_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.employments.forEach { employment ->
                    EmploymentCard(employment) { onEmploymentClick(employment.id) }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Divider()
        Spacer(Modifier.height(16.dp))

        SectionTitle(stringResource(R.string.profile_job_files_title))
        Text(
            text = stringResource(R.string.profile_job_files_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        jobFiles().forEach { file ->
            JobFileCard(file = file, onClick = { selectedJobFile = file })
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = onLogoutClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Logout,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.profile_logout))
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.profile_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    selectedJobFile?.let { file ->
        AlertDialog(
            onDismissRequest = { selectedJobFile = null },
            title = { Text(stringResource(file.nameRes)) },
            text = {
                Text(
                    text = stringResource(file.contentRes),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { selectedJobFile = null }) {
                    Text(stringResource(R.string.common_ok))
                }
            },
        )
    }
}

@Composable
private fun Avatar(avatarUrl: String?, user: User?) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
                Initials(user)
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = stringResource(R.string.profile_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Initials(user: User?) {
    Text(
        text = user?.initials.orEmpty(),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
private fun EmploymentCard(employment: Employment, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClickLabel = stringResource(R.string.dashboard_open), onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = employment.concertTitle,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row {
                FlagChip(employmentRoleLabel(employment.role))
                Spacer(Modifier.width(6.dp))
                FlagChip(employmentStatusLabel(employment.status))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.concert_place, employment.city, employment.venue),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = ConcertFormatter.formatDateTime(employment.startsAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun FlagChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun JobFileCard(file: JobFile, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClickLabel = stringResource(file.nameRes), onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(file.nameRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class JobFile(val nameRes: Int, val contentRes: Int)

@Composable
private fun jobFiles(): List<JobFile> = listOf(
    JobFile(R.string.job_file_scanner_name, R.string.job_file_scanner_content),
    JobFile(R.string.job_file_merch_name, R.string.job_file_merch_content),
    JobFile(R.string.job_file_photographer_name, R.string.job_file_photographer_content),
    JobFile(R.string.job_file_concert_admin_name, R.string.job_file_concert_admin_content),
    JobFile(R.string.job_file_manager_name, R.string.job_file_manager_content),
)

private const val MESSAGE_DURATION_MS = 3000L
