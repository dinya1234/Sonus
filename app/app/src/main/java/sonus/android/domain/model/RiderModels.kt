package sonus.android.domain.model

data class RiderItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val description: String? = null,
    val unit: String? = null,
    val purchased: Boolean = false,
    val purchasedBy: DirectoryUser? = null,
    val purchasedAt: String? = null,
)

data class Rider(
    val id: String,
    val concertId: String,
    val status: String,
    val items: List<RiderItem> = emptyList(),
    val createdBy: DirectoryUser? = null,
    val confirmedBy: DirectoryUser? = null,
    val confirmedAt: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
