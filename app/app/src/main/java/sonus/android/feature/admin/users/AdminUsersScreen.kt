package sonus.android.feature.admin.users

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.LoadingContent
import sonus.android.domain.model.User
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun AdminUsersScreen(
    onBack: () -> Unit,
    viewModel: AdminUsersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ManagerScaffold(
        title = stringResource(R.string.admin_users_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.common_refresh),
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading && state.users.isEmpty() -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.users.isEmpty() -> ErrorContent(
                error = state.error!!,
                onRetry = viewModel::retry,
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

                Button(
                    onClick = viewModel::showCreateDialog,
                    enabled = !state.isSaving && !state.isCreating,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.admin_user_create))
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text(stringResource(R.string.admin_users_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.admin_users_count, state.visibleUsers.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))

                if (state.visibleUsers.isEmpty()) {
                    Text(
                        text = stringResource(R.string.admin_users_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                    )
                } else {
                    state.visibleUsers.forEach { user ->
                        AdminUserRow(
                            user = user,
                            isCurrentUser = user.id == state.currentUserId,
                            enabled = !state.isSaving,
                            onManagerToggle = {
                                viewModel.setManager(user.id, !user.isManager)
                            },
                            onBlockToggle = { viewModel.requestBlockToggle(user) },
                            onDelete = { viewModel.requestDelete(user) },
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    if (state.showCreateDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissCreateDialog,
            title = { Text(stringResource(R.string.admin_user_create_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.admin_user_create_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = state.createEmail,
                        onValueChange = viewModel::onCreateEmailChange,
                        label = { Text(stringResource(R.string.auth_email)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.createPassword,
                        onValueChange = viewModel::onCreatePasswordChange,
                        label = { Text(stringResource(R.string.auth_password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.createFirstName,
                        onValueChange = viewModel::onCreateFirstNameChange,
                        label = { Text(stringResource(R.string.auth_first_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.createLastName,
                        onValueChange = viewModel::onCreateLastNameChange,
                        label = { Text(stringResource(R.string.auth_last_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = state.createPhone,
                        onValueChange = viewModel::onCreatePhoneChange,
                        label = { Text(stringResource(R.string.auth_phone)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = state.createManager,
                            onCheckedChange = viewModel::onCreateManagerChange,
                        )
                        Text(
                            text = stringResource(R.string.profile_manager_chip),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                    state.createError?.let { ErrorBanner(error = it) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::createUser,
                    enabled = !state.isCreating,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.admin_user_create))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissCreateDialog,
                    enabled = !state.isCreating,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    state.pendingBlockUser?.let { user ->
        val blocking = !user.isBlocked
        AlertDialog(
            onDismissRequest = viewModel::dismissBlockDialog,
            title = {
                Text(
                    stringResource(
                        if (blocking) R.string.admin_user_block_title
                        else R.string.admin_user_unblock_title,
                    ),
                )
            },
            text = {
                Text(
                    stringResource(
                        if (blocking) R.string.admin_user_block_message
                        else R.string.admin_user_unblock_message,
                        user.fullName,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmBlockToggle,
                    enabled = !state.isSaving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        stringResource(
                            if (blocking) R.string.admin_user_block_confirm
                            else R.string.admin_user_unblock_confirm,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissBlockDialog,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    state.pendingDeleteUser?.let { user ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            title = { Text(stringResource(R.string.admin_user_delete_title)) },
            text = {
                Text(stringResource(R.string.admin_user_delete_message, user.fullName))
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    enabled = !state.isSaving,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.admin_user_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun AdminUserRow(
    user: User,
    isCurrentUser: Boolean,
    enabled: Boolean,
    onManagerToggle: () -> Unit,
    onBlockToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = user.fullName.ifBlank { user.email },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isCurrentUser) {
                    Text(
                        text = stringResource(R.string.admin_user_self),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = user.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val flags = buildList {
                if (user.isAdmin) add(stringResource(R.string.admin_user_admin_flag))
                if (user.isManager) add(stringResource(R.string.admin_user_manager_flag))
                if (user.isBlocked) add(stringResource(R.string.admin_user_blocked_flag))
            }
            if (flags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = flags.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            val name = user.fullName.ifBlank { user.email }
            val managerLabel = stringResource(
                if (user.isManager) R.string.a11y_remove_manager else R.string.a11y_make_manager,
                name,
            )
            val blockLabel = stringResource(
                if (user.isBlocked) R.string.a11y_unblock_user else R.string.a11y_block_user,
                name,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                OutlinedButton(
                    onClick = onManagerToggle,
                    enabled = enabled,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(end = 8.dp)
                        .semantics { contentDescription = managerLabel },
                ) {
                    Text(
                        stringResource(
                            if (user.isManager) R.string.admin_user_remove_manager
                            else R.string.admin_user_make_manager,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = onBlockToggle,
                    enabled = enabled,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(end = 8.dp)
                        .semantics { contentDescription = blockLabel },
                ) {
                    Text(
                        stringResource(
                            if (user.isBlocked) R.string.admin_user_unblock
                            else R.string.admin_user_block,
                        ),
                    )
                }
                val deleteLabel = stringResource(R.string.a11y_delete_user, name)
                OutlinedButton(
                    onClick = onDelete,
                    enabled = enabled && !isCurrentUser && !user.isAdmin,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = deleteLabel },
                ) {
                    Text(stringResource(R.string.admin_user_delete))
                }
            }
        }
    }
}
