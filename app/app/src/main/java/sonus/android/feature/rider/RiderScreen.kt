package sonus.android.feature.rider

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.FieldError
import sonus.android.core.ui.components.LoadingContent
import sonus.android.core.ui.riderStatusLabel
import sonus.android.domain.model.RiderItem
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun RiderScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: RiderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    ManagerScaffold(
        title = stringResource(R.string.rider_title),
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
            state.isLoading && state.rider == null && !state.riderMissing ->
                LoadingContent(Modifier.padding(padding))

            state.rider == null && !state.riderMissing && state.error != null -> ErrorContent(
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

                state.rider?.let { rider ->
                    Text(
                        stringResource(R.string.rider_status, riderStatusLabel(rider.status)),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (state.riderMissing) {
                    Text(
                        stringResource(R.string.rider_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.rider_items_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                val items = state.rider?.items.orEmpty()
                if (items.isEmpty() && !state.riderMissing) {
                    Text(
                        stringResource(R.string.rider_items_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items.forEach { item ->
                    RiderItemCard(item, state, viewModel)
                }

                val status = state.rider?.status ?: RiderViewModel.STATUS_DRAFT
                val editable = state.canEdit && status == RiderViewModel.STATUS_DRAFT
                if (editable) {
                    Spacer(Modifier.height(20.dp))
                    ItemForm(state, viewModel)
                }

                if (state.canEdit && status == RiderViewModel.STATUS_DRAFT && !state.riderMissing) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = viewModel::confirm,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.rider_confirm))
                    }
                }
                if (state.canEdit && status == RiderViewModel.STATUS_CONFIRMED) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = viewModel::complete,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.rider_complete))
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderItemCard(item: RiderItem, state: RiderUiState, viewModel: RiderViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            val purchaseLabel = stringResource(
                if (item.purchased) R.string.a11y_unmark_purchased else R.string.a11y_mark_purchased,
                item.name,
            )
            val editLabel = stringResource(R.string.a11y_edit, item.name)
            val deleteLabel = stringResource(R.string.a11y_delete, item.name)
            Text(item.name, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.rider_item_row, item.quantity, item.unit.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
            )
            item.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (item.purchased) {
                val by = item.purchasedBy?.fullName.orEmpty()
                Text(
                    stringResource(R.string.rider_purchased_by, by),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                item.purchasedAt?.let {
                    Text(
                        ConcertFormatter.formatDateTime(it),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (state.canEdit && state.rider?.status != RiderViewModel.STATUS_COMPLETED) {
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedButton(
                        onClick = { viewModel.setPurchased(item.id, !item.purchased) },
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = purchaseLabel },
                    ) {
                        Text(
                            stringResource(
                                if (item.purchased) {
                                    R.string.rider_mark_not_purchased
                                } else {
                                    R.string.rider_mark_purchased
                                },
                            ),
                        )
                    }
                    if (state.rider?.status == RiderViewModel.STATUS_DRAFT) {
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.startEdit(item) },
                            enabled = !state.isSaving,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = editLabel },
                        ) {
                            Text(stringResource(R.string.manager_edit))
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.deleteItem(item.id) },
                            enabled = !state.isSaving,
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

@Composable
private fun ItemForm(state: RiderUiState, viewModel: RiderViewModel) {
    Text(
        stringResource(
            if (state.editingId == null) R.string.rider_item_add else R.string.rider_item_edit,
        ),
        style = MaterialTheme.typography.titleMedium,
    )
    OutlinedTextField(
        value = state.itemName,
        onValueChange = viewModel::onItemNameChange,
        label = { Text(stringResource(R.string.rider_field_name)) },
        isError = state.nameError != null,
        modifier = Modifier.fillMaxWidth(),
    )
    FieldError(state.nameError)
    OutlinedTextField(
        value = state.itemDescription,
        onValueChange = viewModel::onItemDescriptionChange,
        label = { Text(stringResource(R.string.rider_field_description)) },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.itemQuantity,
        onValueChange = viewModel::onItemQuantityChange,
        label = { Text(stringResource(R.string.rider_field_quantity)) },
        isError = state.quantityError != null,
        modifier = Modifier.fillMaxWidth(),
    )
    FieldError(state.quantityError)
    OutlinedTextField(
        value = state.itemUnit,
        onValueChange = viewModel::onItemUnitChange,
        label = { Text(stringResource(R.string.rider_field_unit)) },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Row {
        Button(
            onClick = viewModel::saveItem,
            enabled = !state.isSaving,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.manager_save))
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = viewModel::clearItemForm,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.common_cancel))
        }
    }
}
