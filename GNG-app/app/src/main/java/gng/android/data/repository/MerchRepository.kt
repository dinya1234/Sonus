package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.MerchCartLine
import gng.android.domain.model.MerchItem
import gng.android.domain.model.MerchOperation
import gng.android.domain.model.MerchStats

interface MerchRepository {
    suspend fun getItems(concertId: String): ApiResult<List<MerchItem>>

    suspend fun getOperations(concertId: String): ApiResult<List<MerchOperation>>

    suspend fun getStats(concertId: String): ApiResult<MerchStats>

    suspend fun sell(
        concertId: String,
        idempotencyKey: String,
        lines: List<MerchCartLine>,
    ): ApiResult<MerchOperation>

    suspend fun getManagerItems(concertId: String): ApiResult<List<MerchItem>>

    suspend fun createItem(
        concertId: String,
        name: String,
        description: String?,
        price: Double,
        availableQuantity: Int,
        imageUrl: String?,
    ): ApiResult<MerchItem>

    suspend fun updateItem(
        concertId: String,
        itemId: String,
        name: String,
        description: String?,
        price: Double,
        availableQuantity: Int,
        imageUrl: String?,
    ): ApiResult<MerchItem>

    suspend fun deleteItem(concertId: String, itemId: String): ApiResult<Unit>
}
