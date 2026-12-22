package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.MerchItemRequestDto
import sonus.android.data.remote.dto.SellMerchItemDto
import sonus.android.data.remote.dto.SellMerchRequestDto
import sonus.android.data.remote.toDomain
import sonus.android.domain.model.MerchCartLine
import sonus.android.domain.model.MerchItem
import sonus.android.domain.model.MerchOperation
import sonus.android.domain.model.MerchStats
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MerchRepositoryImpl @Inject constructor(
    private val api: SonusApi,
    private val errorMapper: ErrorMapper,
) : MerchRepository {

    override suspend fun getItems(concertId: String): ApiResult<List<MerchItem>> =
        safeApiCall(errorMapper) { api.getMerchItems(concertId).map { it.toDomain() } }

    override suspend fun getOperations(concertId: String): ApiResult<List<MerchOperation>> =
        safeApiCall(errorMapper) { api.getMerchOperations(concertId).map { it.toDomain() } }

    override suspend fun getStats(concertId: String): ApiResult<MerchStats> =
        safeApiCall(errorMapper) { api.getMerchStats(concertId).toDomain() }

    override suspend fun sell(
        concertId: String,
        idempotencyKey: String,
        lines: List<MerchCartLine>,
    ): ApiResult<MerchOperation> = safeApiCall(errorMapper) {
        api.sellMerch(
            concertId = concertId,
            idempotencyKey = idempotencyKey,
            body = SellMerchRequestDto(
                items = lines.map { SellMerchItemDto(itemId = it.itemId, quantity = it.quantity) },
            ),
        ).toDomain()
    }

    override suspend fun getManagerItems(concertId: String): ApiResult<List<MerchItem>> =
        safeApiCall(errorMapper) { api.getManagerMerchItems(concertId).map { it.toDomain() } }

    override suspend fun createItem(
        concertId: String,
        name: String,
        description: String?,
        price: Double,
        availableQuantity: Int,
        imageUrl: String?,
    ): ApiResult<MerchItem> = safeApiCall(errorMapper) {
        api.createMerchItem(concertId, request(name, description, price, availableQuantity, imageUrl))
            .toDomain()
    }

    override suspend fun updateItem(
        concertId: String,
        itemId: String,
        name: String,
        description: String?,
        price: Double,
        availableQuantity: Int,
        imageUrl: String?,
    ): ApiResult<MerchItem> = safeApiCall(errorMapper) {
        api.updateMerchItem(
            concertId,
            itemId,
            request(name, description, price, availableQuantity, imageUrl),
        ).toDomain()
    }

    override suspend fun deleteItem(concertId: String, itemId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteMerchItem(concertId, itemId)
            Unit
        }

    private fun request(
        name: String,
        description: String?,
        price: Double,
        availableQuantity: Int,
        imageUrl: String?,
    ) = MerchItemRequestDto(
        name = name.trim(),
        description = description?.trim()?.ifEmpty { null },
        price = price,
        availableQuantity = availableQuantity,
        imageUrl = imageUrl?.trim()?.ifEmpty { null },
    )
}
