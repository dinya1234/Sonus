package sonus.android.feature.rider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.DashboardRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.data.repository.RiderRepository
import sonus.android.domain.ConcertRules
import sonus.android.domain.model.Rider
import sonus.android.domain.model.RiderItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RiderUiState(
    val rider: Rider? = null,

    val riderMissing: Boolean = false,
    val canEdit: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val editingId: String? = null,
    val itemName: String = "",
    val itemDescription: String = "",
    val itemQuantity: String = "",
    val itemUnit: String = "",
    val nameError: UiText? = null,
    val quantityError: UiText? = null,
    val error: UiError? = null,
    val actionError: UiError? = null,
    val message: UiText? = null,
)

@HiltViewModel
class RiderViewModel @Inject constructor(
    private val riderRepository: RiderRepository,
    private val dashboardRepository: DashboardRepository,
    private val profileRepository: ProfileRepository,
    private val sessionManager: SessionManager,
) : ViewModel() {

    private val _state = MutableStateFlow(RiderUiState())
    val state: StateFlow<RiderUiState> = _state.asStateFlow()

    private var concertId: String? = null

    fun load(id: String) {
        concertId = id
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    riderMissing = false,
                    error = null,
                    actionError = null,
                )
            }
            val employments = (profileRepository.getEmployments() as? ApiResult.Success)?.data.orEmpty()
            val mine = employments.firstOrNull {
                it.concertId == id && it.status == ConcertRules.EMPLOYMENT_ACTIVE
            }
            val user = sessionManager.currentUser
            var canEdit = user?.isAdmin == true || user?.isManager == true
            if (mine != null) {
                val dashboard = dashboardRepository.getDashboard(mine.id)
                if (dashboard is ApiResult.Success) {
                    canEdit = canEdit || dashboard.data.rider?.editable == true
                }
            }
            _state.update { it.copy(canEdit = canEdit) }
            loadRider(id)
        }
    }

    fun refresh() {
        val id = concertId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            loadRider(id)
        }
    }

    private suspend fun loadRider(id: String) {
        when (val result = riderRepository.getRider(id)) {
            is ApiResult.Success -> _state.update {
                it.copy(
                    rider = result.data,
                    riderMissing = false,
                    isLoading = false,
                    error = null,
                )
            }

            is ApiResult.Error -> when {
                result.error.kind == ErrorKind.NOT_FOUND &&
                    result.error.code == CODE_RIDER_NOT_FOUND -> _state.update {
                    it.copy(rider = null, riderMissing = true, isLoading = false, error = null)
                }

                else -> _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }

    fun startEdit(item: RiderItem) {
        _state.update {
            it.copy(
                editingId = item.id,
                itemName = item.name,
                itemDescription = item.description.orEmpty(),
                itemQuantity = item.quantity.toString(),
                itemUnit = item.unit.orEmpty(),
                nameError = null,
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
                itemQuantity = "",
                itemUnit = "",
                nameError = null,
                quantityError = null,
                actionError = null,
            )
        }
    }

    fun onItemNameChange(value: String) =
        _state.update { it.copy(itemName = value, nameError = null, actionError = null) }

    fun onItemDescriptionChange(value: String) =
        _state.update { it.copy(itemDescription = value, actionError = null) }

    fun onItemQuantityChange(value: String) =
        _state.update { it.copy(itemQuantity = value, quantityError = null, actionError = null) }

    fun onItemUnitChange(value: String) =
        _state.update { it.copy(itemUnit = value, actionError = null) }

    fun saveItem() {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        val current = _state.value
        val name = current.itemName.trim()
        val quantity = current.itemQuantity.trim().toIntOrNull()
        val nameError = if (name.isEmpty()) UiText.Res(R.string.error_field_required) else null
        val quantityError = if (quantity == null || quantity <= 0) {
            UiText.Res(R.string.rider_invalid_quantity)
        } else {
            null
        }
        if (nameError != null || quantityError != null) {
            _state.update { it.copy(nameError = nameError, quantityError = quantityError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            val editingId = current.editingId
            val result = if (editingId == null) {
                riderRepository.createItem(
                    concertId = id,
                    name = name,
                    description = current.itemDescription,
                    quantity = quantity!!,
                    unit = current.itemUnit,
                )
            } else {
                riderRepository.updateItem(
                    concertId = id,
                    itemId = editingId,
                    name = name,
                    description = current.itemDescription,
                    quantity = quantity!!,
                    unit = current.itemUnit,
                )
            }
            when (result) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            message = UiText.Res(
                                if (editingId == null) R.string.rider_item_created else R.string.rider_item_updated,
                            ),
                        )
                    }
                    clearItemForm()
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = riderError(result.error))
                }
            }
        }
    }

    fun deleteItem(itemId: String) {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = riderRepository.deleteItem(id, itemId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = UiText.Res(R.string.rider_item_deleted)) }
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = riderError(result.error))
                }
            }
        }
    }

    fun setPurchased(itemId: String, purchased: Boolean) {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = riderRepository.setPurchased(id, itemId, purchased)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = UiText.Res(R.string.rider_purchase_done)) }
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = riderError(result.error))
                }
            }
        }
    }

    fun confirm() = changeStatus { riderRepository.confirm(it) }

    fun complete() = changeStatus { riderRepository.complete(it) }

    private fun changeStatus(action: suspend (String) -> ApiResult<Rider>) {
        val id = concertId ?: return
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, actionError = null, message = null) }
            when (val result = action(id)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            message = UiText.Res(
                                if (result.data.status == STATUS_COMPLETED) {
                                    R.string.rider_completed
                                } else {
                                    R.string.rider_confirmed
                                },
                            ),
                        )
                    }
                    reload(id)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSaving = false, actionError = riderError(result.error))
                }
            }
        }
    }

    private suspend fun reload(id: String) {
        when (val result = riderRepository.getRider(id)) {
            is ApiResult.Success -> _state.update {
                it.copy(rider = result.data, riderMissing = false, isSaving = false, error = null)
            }

            is ApiResult.Error -> _state.update {
                it.copy(isSaving = false, actionError = riderError(result.error))
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun riderError(error: UiError): UiError = when (error.code) {
        CODE_NOT_EDITABLE -> error.copy(message = UiText.Res(R.string.rider_not_editable))
        else -> error
    }

    companion object {
        const val CODE_RIDER_NOT_FOUND = "RIDER_NOT_FOUND"
        const val CODE_NOT_EDITABLE = "RIDER_NOT_EDITABLE"
        const val STATUS_DRAFT = "DRAFT"
        const val STATUS_CONFIRMED = "CONFIRMED"
        const val STATUS_COMPLETED = "COMPLETED"
    }
}
