package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.PurchaseRiderItemRequestDto
import gng.android.data.remote.dto.RiderItemRequestDto
import gng.android.data.remote.toDomain
import gng.android.domain.model.Rider
import gng.android.domain.model.RiderItem
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RiderRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
) : RiderRepository {

    override suspend fun getRider(concertId: String): ApiResult<Rider> =
        safeApiCall(errorMapper) { api.getRider(concertId).toDomain() }

    override suspend fun createItem(
        concertId: String,
        name: String,
        description: String?,
        quantity: Int,
        unit: String?,
    ): ApiResult<RiderItem> = safeApiCall(errorMapper) {
        api.createRiderItem(concertId, request(name, description, quantity, unit)).toDomain()
    }

    override suspend fun updateItem(
        concertId: String,
        itemId: String,
        name: String,
        description: String?,
        quantity: Int,
        unit: String?,
    ): ApiResult<RiderItem> = safeApiCall(errorMapper) {
        api.updateRiderItem(concertId, itemId, request(name, description, quantity, unit)).toDomain()
    }

    override suspend fun deleteItem(concertId: String, itemId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteRiderItem(concertId, itemId)
            Unit
        }

    override suspend fun setPurchased(
        concertId: String,
        itemId: String,
        purchased: Boolean,
    ): ApiResult<RiderItem> = safeApiCall(errorMapper) {
        api.setRiderItemPurchased(
            concertId,
            itemId,
            PurchaseRiderItemRequestDto(purchased = purchased),
        ).toDomain()
    }

    override suspend fun confirm(concertId: String): ApiResult<Rider> =
        safeApiCall(errorMapper) { api.confirmRider(concertId).toDomain() }

    override suspend fun complete(concertId: String): ApiResult<Rider> =
        safeApiCall(errorMapper) { api.completeRider(concertId).toDomain() }

    private fun request(
        name: String,
        description: String?,
        quantity: Int,
        unit: String?,
    ) = RiderItemRequestDto(
        name = name.trim(),
        description = description?.trim()?.ifEmpty { null },
        quantity = quantity,
        unit = unit?.trim()?.ifEmpty { null },
    )
}
