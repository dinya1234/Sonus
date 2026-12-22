package sonus.android.feature.merch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.MerchRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.MerchCartLine
import sonus.android.domain.model.MerchItem
import sonus.android.domain.model.MerchOperation
import sonus.android.domain.model.MerchPendingSale
import sonus.android.domain.model.MerchStats
import sonus.android.domain.MerchFileParser
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class MerchUiState(
    val mode: String = MerchViewModel.MODE_SELL,
    val items: List<MerchItem> = emptyList(),
    val operations: List<MerchOperation> = emptyList(),
    val stats: MerchStats? = null,
    val cart: Map<String, Int> = emptyMap(),
    val pendingSale: MerchPendingSale? = null,
    val lastOperation: MerchOperation? = null,
    val canSell: Boolean = false,
    val canManage: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val editingId: String? = null,
    val itemName: String = "",
    val itemDescription: String = "",
    val itemPrice: String = "",
    val itemQuantity: String = "",
    val itemImageUrl: String = "",
    val nameError: UiText? = null,
    val priceError: UiText? = null,
    val quantityError: UiText? = null,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
    val isImporting: Boolean = false,
    val importMessage: UiText? = null,
    val importError: UiError? = null,
    val loadedImportFileName: String? = null,
)

@HiltViewModel
class MerchViewModel @Inject constructor(
    private val merchRepository: MerchRepository,
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(MerchUiState())
    val state: StateFlow<MerchUiState> = _state.asStateFlow()

    private var concertId: String? = null

    fun load(id: String) {
        concertId = id
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, actionError = null) }
            val employments = profileRepository.getEmployments()
            val list = (employments as? ApiResult.Success)?.data.orEmpty()
            val canManage = ConcertRules.canManageConcert(sessionManager.currentUser, list, id)
            val canSell = ConcertRules.canMerchConcert(sessionManager.currentUser, list, id)
            if (!canSell && !canManage) {
                _state.update {
                    it.copy(isLoading = false, error = UiError(ErrorKind.FORBIDDEN))
                }
                return@launch
            }
            _state.update { it.copy(canSell = canSell, canManage = canManage) }
            loadData(id)
        }
    }

    fun refresh() {
        val id = concertId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            loadData(id)
        }
    }

    fun onModeChange(mode: String) {
        _state.update { it.copy(mode = mode, actionError = null, message = null) }
    }

    fun onQuantityChange(itemId: String, delta: Int) {
        _state.update { current ->
            val item = current.items.firstOrNull { it.id == itemId }
            val max = item?.availableQuantity ?: Int.MAX_VALUE
            val next = (current.cart[itemId] ?: 0).plus(delta).coerceIn(0, max)
            val cart = if (next == 0) current.cart - itemId else current.cart + (itemId to next)
            current.copy(
                cart = cart,
                pendingSale = null,
                actionError = null,
                message = null,
            )
        }
    }

    fun clearCart() {
        _state.update {
            it.copy(
                cart = emptyMap(),
                pendingSale = null,
                lastOperation = null,
                actionError = null,
                message = null,
            )
        }
    }

    fun sell() {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        val current = _state.value
        val pending = current.pendingSale
        val lines = pending?.lines ?: current.cart.map { (itemId, quantity) ->
            MerchCartLine(itemId = itemId, quantity = quantity)
        }
        if (lines.isEmpty()) {
            _state.update {
                it.copy(actionError = UiError(ErrorKind.VALIDATION, message = UiText.Res(R.string.merch_cart_empty)))
            }
            return
        }
        val key = pending?.key ?: UUID.randomUUID().toString()

        viewModelScope.launch {
            _state.update {
                it.copy(isSaving = true, actionError = null, message = null, lastOperation = null)
            }
            when (val result = merchRepository.sell(id, key, lines)) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            pendingSale = null,
                            cart = emptyMap(),
                            lastOperation = result.data,
                            operations = listOf(result.data) + state.operations,
                            message = UiText.Res(R.string.merch_sell_done),
                        )
                    }
                    refreshStats(id)
                }

                is ApiResult.Error -> _state.update { state ->
                                        state.copy(
                        isSaving = false,
                        pendingSale = MerchPendingSale(key, lines),
                        actionError = merchError(result.error),
                    )
                }
            }
        }
    }

    fun retrySell() = sell()

    fun startEdit(item: MerchItem) {
        _state.update {
            it.copy(
                editingId = item.id,
                itemName = item.name,
                itemDescription = item.description.orEmpty(),
                itemPrice = item.price.toString(),
                itemQuantity = item.availableQuantity.toString(),
                itemImageUrl = item.imageUrl.orEmpty(),
                nameError = null,
                priceError = null,
                quantityError = null,
                actionError = null,
                message = null,
            )
        }
    }

    fun clearItemForm() {
        _state.update {
            it.copy(
                editingId = null,
                itemName = "",
                itemDescription = "",
                itemPrice = "",
                itemQuantity = "",
                itemImageUrl = "",
                nameError = null,
                priceError = null,
                quantityError = null,
                actionError = null,
            )
        }
    }

    fun onItemNameChange(value: String) =
        _state.update { it.copy(itemName = value, nameError = null, actionError = null) }

    fun onItemDescriptionChange(value: String) =
        _state.update { it.copy(itemDescription = value, actionError = null) }

    fun onItemPriceChange(value: String) =
        _state.update { it.copy(itemPrice = value, priceError = null, actionError = null) }

    fun onItemQuantityChange(value: String) =
        _state.update { it.copy(itemQuantity = value, quantityError = null, actionError = null) }

    fun onItemImageUrlChange(value: String) =
        _state.update { it.copy(itemImageUrl = value, actionError = null) }

    fun saveItem() {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        val current = _state.value
        val name = current.itemName.trim()
        val price = current.itemPrice.trim().toDoubleOrNull()
        val quantity = current.itemQuantity.trim().toIntOrNull()
        val nameError = if (name.isEmpty()) UiText.Res(R.string.error_field_required) else null
        val priceError = if (price == null || price < 0) {
            UiText.Res(R.string.merch_invalid_price)
        } else {
            null
        }
        val quantityError = if (quantity == null || quantity < 0) {
            UiText.Res(R.string.merch_invalid_quantity)
        } else {
            null
        }
        if (nameError != null || priceError != null || quantityError != null) {
            _state.update {
                it.copy(nameError = nameError, priceError = priceError, quantityError = quantityError)
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            val editingId = current.editingId
            val result = if (editingId == null) {
                merchRepository.createItem(
                    concertId = id,
                    name = name,
                    description = current.itemDescription,
                    price = price!!,
                    availableQuantity = quantity!!,
                    imageUrl = current.itemImageUrl,
                )
            } else {
                merchRepository.updateItem(
                    concertId = id,
                    itemId = editingId,
                    name = name,
                    description = current.itemDescription,
                    price = price!!,
                    availableQuantity = quantity!!,
                    imageUrl = current.itemImageUrl,
                )
            }
            when (result) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            message = UiText.Res(
                                if (editingId == null) R.string.merch_item_created else R.string.merch_item_updated,
                            ),
                        )
                    }
                    clearItemForm()
                    reloadManageData(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = merchError(result.error))
                }
            }
        }
    }

    fun deleteItem(itemId: String) {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = merchRepository.deleteItem(id, itemId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = UiText.Res(R.string.merch_item_deleted)) }
                    reloadManageData(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = merchError(result.error))
                }
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private suspend fun loadData(id: String) = coroutineScope {
        val itemsDeferred = async { merchRepository.getItems(id) }
        val operationsDeferred = async { merchRepository.getOperations(id) }
        val statsDeferred = async { merchRepository.getStats(id) }

        val itemsResult = itemsDeferred.await()
        val operationsResult = operationsDeferred.await()
        val statsResult = statsDeferred.await()

        _state.update { current ->
            var next = current.copy(isLoading = false)
            when (itemsResult) {
                is ApiResult.Success -> next = next.copy(items = itemsResult.data)
                is ApiResult.Error -> if (next.error == null) next = next.copy(error = itemsResult.error)
            }
            when (operationsResult) {
                is ApiResult.Success -> next = next.copy(operations = operationsResult.data)
                is ApiResult.Error -> if (next.error == null) next = next.copy(error = operationsResult.error)
            }
            when (statsResult) {
                is ApiResult.Success -> next = next.copy(stats = statsResult.data)
                is ApiResult.Error -> if (next.error == null) next = next.copy(error = statsResult.error)
            }
            next
        }
    }

    fun importItems(fileName: String?, content: String) {
        val id = concertId ?: return
        if (_state.value.isImporting) return
        when (val parsed = MerchFileParser.parse(fileName, content)) {
            MerchFileParser.Result.Empty -> _state.update {
                it.copy(
                    importError = null,
                    importMessage = UiText.Res(R.string.merch_import_empty),
                    loadedImportFileName = fileName,
                )
            }

            MerchFileParser.Result.Invalid -> _state.update {
                it.copy(
                    importError = null,
                    importMessage = UiText.Res(R.string.merch_import_invalid),
                    loadedImportFileName = fileName,
                )
            }

            is MerchFileParser.Result.Valid -> {
                viewModelScope.launch {
                    _state.update {
                        it.copy(
                            isImporting = true,
                            importError = null,
                            importMessage = null,
                            loadedImportFileName = fileName,
                        )
                    }
                    var created = 0
                    var failed: UiError? = null
                    for (item in parsed.items) {
                        when (val result = merchRepository.createItem(
                            concertId = id,
                            name = item.name,
                            description = item.description,
                            price = item.price,
                            availableQuantity = item.availableQuantity,
                            imageUrl = item.imageUrl,
                        )) {
                            is ApiResult.Success -> created++
                            is ApiResult.Error -> {
                                failed = result.error
                                break
                            }
                        }
                    }
                    _state.update {
                        it.copy(
                            isImporting = false,
                            importError = failed?.let(::merchError),
                            importMessage = when {
                                failed == null -> UiText.Res(R.string.merch_import_result, listOf(created))
                                created > 0 -> UiText.Res(
                                    R.string.merch_import_partial,
                                    listOf(created, parsed.items.size - created),
                                )
                                else -> null
                            },
                        )
                    }
                    reloadManageData(id)
                }
            }
        }
    }

    private suspend fun reloadManageData(id: String) = coroutineScope {
        val itemsDeferred = async { merchRepository.getManagerItems(id) }
        val statsDeferred = async { merchRepository.getStats(id) }

        val itemsResult = itemsDeferred.await()
        val statsResult = statsDeferred.await()

        _state.update { current ->
            var next = current.copy(isSaving = false)
            when (itemsResult) {
                is ApiResult.Success -> next = next.copy(items = itemsResult.data)
                is ApiResult.Error -> if (next.actionError == null) {
                    next = next.copy(actionError = itemsResult.error)
                }
            }
            when (statsResult) {
                is ApiResult.Success -> next = next.copy(stats = statsResult.data)
                is ApiResult.Error -> if (next.actionError == null) {
                    next = next.copy(actionError = statsResult.error)
                }
            }
            next
        }
    }

    private suspend fun refreshStats(id: String) {
        when (val result = merchRepository.getStats(id)) {
            is ApiResult.Success -> _state.update { it.copy(stats = result.data) }
            is ApiResult.Error -> Unit
        }
    }

    private fun merchError(error: UiError): UiError = when (error.code) {
        CODE_OUT_OF_STOCK -> error.copy(message = UiText.Res(R.string.merch_out_of_stock))
        CODE_KEY_REUSED -> error.copy(message = UiText.Res(R.string.merch_idempotency_reused))
        else -> error
    }

    companion object {
        const val MODE_SELL = "SELL"
        const val MODE_HISTORY = "HISTORY"
        const val MODE_STATS = "STATS"
        const val MODE_MANAGE = "MANAGE"

        const val CODE_OUT_OF_STOCK = "MERCH_OUT_OF_STOCK"
        const val CODE_KEY_REUSED = "IDEMPOTENCY_KEY_REUSED"
    }
}
