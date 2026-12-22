package sonus.android.feature.merch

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sonus.android.R
import sonus.android.core.ui.ConcertFormatter
import sonus.android.core.ui.asString
import sonus.android.core.ui.components.EmptyContent
import sonus.android.core.ui.components.ErrorBanner
import sonus.android.core.ui.components.ErrorContent
import sonus.android.core.ui.components.FieldError
import sonus.android.core.ui.components.LoadingContent
import sonus.android.domain.model.MerchItem
import sonus.android.domain.model.MerchOperation
import sonus.android.feature.manager.components.ChoiceRow
import sonus.android.feature.manager.components.ManagerScaffold

@Composable
fun MerchScreen(
    concertId: String,
    onBack: () -> Unit,
    viewModel: MerchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(concertId) {
        viewModel.load(concertId)
    }

    ManagerScaffold(
        title = stringResource(R.string.merch_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { viewModel.refresh() },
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
            state.isLoading && state.items.isEmpty() && state.stats == null ->
                LoadingContent(Modifier.padding(padding))

            state.error != null && state.items.isEmpty() && state.stats == null -> ErrorContent(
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

                val modes = buildList {
                    add(MerchViewModel.MODE_SELL to stringResource(R.string.merch_mode_sell))
                    add(MerchViewModel.MODE_HISTORY to stringResource(R.string.merch_mode_history))
                    add(MerchViewModel.MODE_STATS to stringResource(R.string.merch_mode_stats))
                    if (state.canManage) {
                        add(MerchViewModel.MODE_MANAGE to stringResource(R.string.merch_mode_manage))
                    }
                }
                ChoiceRow(
                    label = stringResource(R.string.merch_title),
                    options = modes,
                    selectedValue = state.mode,
                    onSelect = viewModel::onModeChange,
                )
                Spacer(Modifier.height(16.dp))

                when (state.mode) {
                    MerchViewModel.MODE_HISTORY -> HistoryMode(state.operations)
                    MerchViewModel.MODE_STATS -> StatsMode(state)
                    MerchViewModel.MODE_MANAGE -> if (state.canManage) {
                        ManageMode(state, viewModel)
                    } else {
                        Text(stringResource(R.string.error_forbidden))
                    }
                    else -> SellMode(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun SellMode(state: MerchUiState, viewModel: MerchViewModel) {
    if (state.items.isEmpty()) {
        EmptyContent(stringResource(R.string.merch_items_empty))
        return
    }
    state.items.forEach { item ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                item.description?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    stringResource(R.string.merch_price, item.price),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    stringResource(R.string.merch_available, item.availableQuantity),
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val decreaseLabel = stringResource(
                        R.string.a11y_decrease_quantity,
                        item.name,
                    )
                    val increaseLabel = stringResource(
                        R.string.a11y_increase_quantity,
                        item.name,
                    )
                    val quantity = state.cart[item.id] ?: 0
                    val quantityLabel = stringResource(
                        R.string.a11y_cart_quantity,
                        item.name,
                        quantity,
                    )
                    IconButton(
                        onClick = { viewModel.onQuantityChange(item.id, -1) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = decreaseLabel,
                        )
                    }
                    Text(
                        text = quantity.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .semantics { contentDescription = quantityLabel },
                    )
                    IconButton(
                        onClick = { viewModel.onQuantityChange(item.id, 1) },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = increaseLabel,
                        )
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.merch_cart_title),
        style = MaterialTheme.typography.titleMedium,
    )
    val lines = state.items.filter { (state.cart[it.id] ?: 0) > 0 }
    if (lines.isEmpty()) {
        Text(stringResource(R.string.merch_cart_empty), style = MaterialTheme.typography.bodySmall)
    } else {
        lines.forEach { item ->
            val quantity = state.cart[item.id] ?: 0
            Text(
                stringResource(
                    R.string.merch_cart_line,
                    item.name,
                    quantity,
                    item.price * quantity,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = viewModel::clearCart,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.merch_cart_clear))
        }
    }

    Spacer(Modifier.height(12.dp))
    Button(
        onClick = if (state.pendingSale != null) viewModel::retrySell else viewModel::sell,
        enabled = !state.isSaving && state.canSell,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(
            stringResource(
                if (state.pendingSale != null) R.string.merch_retry else R.string.merch_sell,
            ),
        )
    }

    state.lastOperation?.let { operation ->
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.merch_last_sale),
            style = MaterialTheme.typography.titleMedium,
        )
        OperationCard(operation)
    }
}

@Composable
private fun HistoryMode(operations: List<MerchOperation>) {
    if (operations.isEmpty()) {
        EmptyContent(stringResource(R.string.merch_history_empty))
        return
    }
    operations.forEach { operation ->
        OperationCard(operation)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun OperationCard(operation: MerchOperation) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                stringResource(R.string.merch_operation_total, operation.totalAmount),
                style = MaterialTheme.typography.titleSmall,
            )
            operation.createdAt?.let {
                Text(
                    ConcertFormatter.formatDateTime(it),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            operation.seller?.let {
                Text(
                    stringResource(R.string.merch_seller, it.fullName),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            operation.items.forEach { line ->
                Text(
                    stringResource(
                        R.string.merch_operation_line,
                        line.name,
                        line.quantity,
                        line.lineTotal,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun StatsMode(state: MerchUiState) {
    val stats = state.stats
    if (stats == null) {
        Text(stringResource(R.string.common_loading))
        return
    }
    StatLine(
        stringResource(R.string.merch_stat_items),
        stringResource(
            R.string.merch_stats_value,
            stats.itemsSold,
            stats.itemsTotal,
            stats.itemsRemaining,
        ),
    )
    StatLine(
        stringResource(R.string.merch_stat_operations),
        stats.operationsCount.toString(),
    )
    StatLine(
        stringResource(R.string.merch_stat_revenue),
        stringResource(R.string.merch_price, stats.revenue),
    )
}

@Composable
private fun ManageMode(state: MerchUiState, viewModel: MerchViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var readingFile by remember { mutableStateOf(false) }
    var fileError by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            readingFile = true
            fileError = false
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val name = context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    val content = context.contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?.toString(Charsets.UTF_8)
                    name to content
                }.getOrNull()
            }
            readingFile = false
            val content = loaded?.second
            if (content == null) {
                fileError = true
            } else {
                viewModel.importItems(loaded.first, content)
            }
        }
    }

    Text(
        stringResource(R.string.merch_mode_manage),
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(Modifier.height(12.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = {
                showEditor = true
                viewModel.clearItemForm()
            },
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.merch_item_add))
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = { filePicker.launch("*/*") },
            enabled = !readingFile && !state.isImporting,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(
                    if (readingFile || state.isImporting) R.string.merch_import_loading
                    else R.string.merch_import_pick_file_short,
                ),
            )
        }
    }

    Spacer(Modifier.height(12.dp))
    Text(
        stringResource(R.string.merch_import_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    if (fileError) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.merch_import_file_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    state.loadedImportFileName?.let { name ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.merch_import_file_loaded, name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    state.importMessage?.let { message ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = message.asString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    state.importError?.let { error ->
        Spacer(Modifier.height(8.dp))
        ErrorBanner(error = error)
    }

    LaunchedEffect(state.editingId) {
        if (state.editingId != null) showEditor = true
    }

    if (showEditor) {
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(
                    if (state.editingId == null) R.string.merch_item_add else R.string.merch_item_edit,
                ),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
                showEditor = false
                viewModel.clearItemForm()
            }) {
                Text(stringResource(R.string.common_cancel))
            }
        }
        OutlinedTextField(
            value = state.itemName,
            onValueChange = viewModel::onItemNameChange,
            label = { Text(stringResource(R.string.merch_field_name)) },
            isError = state.nameError != null,
            modifier = Modifier.fillMaxWidth(),
        )
        FieldError(state.nameError)
        OutlinedTextField(
            value = state.itemDescription,
            onValueChange = viewModel::onItemDescriptionChange,
            label = { Text(stringResource(R.string.merch_field_description)) },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.itemPrice,
            onValueChange = viewModel::onItemPriceChange,
            label = { Text(stringResource(R.string.merch_field_price)) },
            isError = state.priceError != null,
            modifier = Modifier.fillMaxWidth(),
        )
        FieldError(state.priceError)
        OutlinedTextField(
            value = state.itemQuantity,
            onValueChange = viewModel::onItemQuantityChange,
            label = { Text(stringResource(R.string.merch_field_quantity)) },
            isError = state.quantityError != null,
            modifier = Modifier.fillMaxWidth(),
        )
        FieldError(state.quantityError)
        OutlinedTextField(
            value = state.itemImageUrl,
            onValueChange = viewModel::onItemImageUrlChange,
            label = { Text(stringResource(R.string.merch_field_image_url)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = viewModel::saveItem,
                enabled = !state.isSaving,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (state.editingId == null) R.string.merch_item_add_confirm
                        else R.string.manager_save,
                    ),
                )
            }
        }
    }

    Spacer(Modifier.height(20.dp))
    Text(
        stringResource(R.string.merch_items_title),
        style = MaterialTheme.typography.titleMedium,
    )
    if (state.items.isEmpty()) {
        EmptyContent(stringResource(R.string.merch_items_empty))
        return
    }
    state.items.forEach { item ->
        MerchManageRow(item, viewModel, state.isSaving)
    }
}

@Composable
private fun MerchManageRow(item: MerchItem, viewModel: MerchViewModel, isSaving: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.merch_manage_row, item.price, item.availableQuantity),
                style = MaterialTheme.typography.bodySmall,
            )
            Row {
                val editLabel = stringResource(R.string.a11y_edit, item.name)
                val deleteLabel = stringResource(R.string.a11y_delete, item.name)
                OutlinedButton(
                    onClick = { viewModel.startEdit(item) },
                    enabled = !isSaving,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = editLabel },
                ) {
                    Text(stringResource(R.string.manager_edit))
                }
                Spacer(Modifier.padding(8.dp))
                OutlinedButton(
                    onClick = { viewModel.deleteItem(item.id) },
                    enabled = !isSaving,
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

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
