package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class RiderItemRequestDto(
    val name: String,
    val description: String? = null,
    val quantity: Int,
    val unit: String? = null,
)

@Serializable
data class RiderItemResponseDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val quantity: Int,
    val unit: String? = null,
    val purchased: Boolean = false,
    val purchasedBy: UserSummaryDto? = null,
    val purchasedAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class PurchaseRiderItemRequestDto(
    val purchased: Boolean,
)

@Serializable
data class RiderResponseDto(
    val id: String,
    val concertId: String,

    val status: String,
    val createdBy: UserSummaryDto? = null,
    val confirmedBy: UserSummaryDto? = null,
    val confirmedAt: String? = null,
    val items: List<RiderItemResponseDto> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
