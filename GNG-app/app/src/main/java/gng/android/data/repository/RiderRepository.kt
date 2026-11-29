package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.Rider
import gng.android.domain.model.RiderItem

interface RiderRepository {
    suspend fun getRider(concertId: String): ApiResult<Rider>

    suspend fun createItem(
        concertId: String,
        name: String,
        description: String?,
        quantity: Int,
        unit: String?,
    ): ApiResult<RiderItem>

    suspend fun updateItem(
        concertId: String,
        itemId: String,
        name: String,
        description: String?,
        quantity: Int,
        unit: String?,
    ): ApiResult<RiderItem>

    suspend fun deleteItem(concertId: String, itemId: String): ApiResult<Unit>

    suspend fun setPurchased(concertId: String, itemId: String, purchased: Boolean): ApiResult<RiderItem>

    suspend fun confirm(concertId: String): ApiResult<Rider>

    suspend fun complete(concertId: String): ApiResult<Rider>
}
