package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class DashboardConcertDto(
    val id: String,
    val title: String,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
    val pinnedText: String? = null,
    val contacts: String? = null,
)

@Serializable
data class DashboardTicketsDto(
    val total: Int = 0,
    val scanned: Int = 0,
    val remaining: Int = 0,
)

@Serializable
data class DashboardAccessListDto(
    val total: Int = 0,
    val checked: Int = 0,
    val remaining: Int = 0,
)

@Serializable
data class DashboardRiderDto(
    val exists: Boolean = false,
    val status: String? = null,
    val itemsTotal: Int = 0,
    val itemsPurchased: Int = 0,
    val itemsRemaining: Int = 0,
    val editable: Boolean = false,
)

@Serializable
data class DashboardResponseDto(
    val employmentId: String,
    val role: String,
    val status: String,
    val concert: DashboardConcertDto,
    val tickets: DashboardTicketsDto? = null,
    val accessList: DashboardAccessListDto? = null,
    val merch: MerchStatsResponseDto? = null,
    val rider: DashboardRiderDto? = null,
)

@Serializable
data class GuideResponseDto(
    val id: String,
    val role: String,
    val title: String,
    val content: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
