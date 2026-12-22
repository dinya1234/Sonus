package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class MerchItemRequestDto(
    val name: String,
    val description: String? = null,
    val price: Double,
    val availableQuantity: Int,
    val imageUrl: String? = null,
)

@Serializable
data class MerchItemResponseDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val price: Double,
    val availableQuantity: Int,
    val imageUrl: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class SellMerchItemDto(
    val itemId: String,
    val quantity: Int,
)

@Serializable
data class SellMerchRequestDto(
    val items: List<SellMerchItemDto>,
)

@Serializable
data class MerchOperationItemDto(
    val itemId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Double,
    val lineTotal: Double,
)

@Serializable
data class MerchOperationResponseDto(
    val id: String,
    val concertId: String,
    val seller: UserSummaryDto? = null,
    val totalAmount: Double,
    val items: List<MerchOperationItemDto> = emptyList(),
    val createdAt: String? = null,
)

@Serializable
data class MerchStatsResponseDto(
    val concertId: String,
    val itemsTotal: Int = 0,
    val itemsSold: Int = 0,
    val itemsRemaining: Int = 0,
    val operationsCount: Int = 0,
    val revenue: Double = 0.0,
)
