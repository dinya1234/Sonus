package sonus.android.domain.model

data class Concert(
    val id: String,
    val title: String,
    val description: String? = null,
    val pinnedText: String? = null,
    val contacts: String? = null,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
)

data class ConcertPage(
    val items: List<Concert> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)

data class Employment(
    val id: String,
    val concertId: String,
    val concertTitle: String,
    val city: String,
    val venue: String,
    val startsAt: String,
    val role: String,
    val status: String,
)
