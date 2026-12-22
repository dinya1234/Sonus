package sonus.android.feature.manager.staff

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import sonus.android.core.ui.employmentRoleLabel
import sonus.android.core.ui.employmentStatusLabel
import sonus.android.feature.manager.components.ChoiceRow
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun StaffScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: StaffViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }
    ManagerScaffold(
        title = stringResource(R.string.manager_staff_title),
        onBack = onBack,
    ) { padding ->
        when {
            state.isLoading && state.staff.isEmpty() -> LoadingContent(Modifier.padding(padding))

            state.error != null && state.staff.isEmpty() -> ErrorContent(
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
                        state.message!!.asString(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                Text(
                    stringResource(R.string.manager_staff_assign),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    label = { Text(stringResource(R.string.manager_staff_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(
                        onClick = viewModel::search,
                        enabled = state.query.isNotBlank() && !state.isSearching,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.manager_staff_find))
                    }
                    Spacer(Modifier.padding(8.dp))
                    Button(
                        onClick = { viewModel.assign(concertId) },
                        enabled = state.selectedUser != null && !state.isSaving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.manager_staff_add))
                    }
                }

                if (state.isSearching) {
                    Text(stringResource(R.string.common_loading))
                }
                state.selectedUser?.let { selected ->
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.manager_staff_selected, selected.fullName))
                }
                state.searchResults.forEach { user ->
                    OutlinedButton(
                        onClick = { viewModel.onUserSelected(user) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(listOf(user.fullName, user.email).filterNotNull().joinToString(" · "))
                    }
                }

                Spacer(Modifier.height(12.dp))
                ChoiceRow(
                    label = stringResource(R.string.manager_staff_role),
                    options = state.availableRoles.map { it to employmentRoleLabel(it) },
                    selectedValue = state.selectedRole,
                    onSelect = viewModel::onRoleSelected,
                )

                Spacer(Modifier.height(24.dp))
                Divider()
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.manager_staff_list),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                if (state.staff.isEmpty()) {
                    Text(stringResource(R.string.manager_staff_empty))
                }
                state.staff.forEach { member ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            val deleteLabel = stringResource(R.string.a11y_delete, member.userName)
                            Text(member.userName, style = MaterialTheme.typography.titleSmall)
                            member.email?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text(
                                stringResource(
                                    R.string.manager_staff_status,
                                    employmentStatusLabel(member.status),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(Modifier.height(8.dp))
                            if (viewModel.canEditRole(member.role)) {
                                ChoiceRow(
                                    label = stringResource(R.string.manager_staff_role),
                                    options = state.availableRoles
                                        .map { it to employmentRoleLabel(it) },
                                    selectedValue = member.role,
                                    onSelect = { viewModel.changeRole(concertId, member.id, it) },
                                )
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.manager_staff_role_readonly,
                                        employmentRoleLabel(member.role),
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.remove(concertId, member.id) },
                                enabled = !state.isSaving && viewModel.canRemove(member.role),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { contentDescription = deleteLabel },
                            ) {
                                Text(stringResource(R.string.manager_remove))
                            }
                        }
                    }
                }
            }
        }
    }
}
