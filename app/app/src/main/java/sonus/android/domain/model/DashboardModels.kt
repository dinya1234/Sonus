package sonus.android.domain.model

data class DashboardConcert(
    val id: String,
    val title: String,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
    val pinnedText: String? = null,
    val contacts: String? = null,
)

data class DashboardCounts(
    val total: Int = 0,
    val done: Int = 0,
    val remaining: Int = 0,
)

data class DashboardRiderSummary(
    val exists: Boolean = false,
    val status: String? = null,
    val itemsTotal: Int = 0,
    val itemsPurchased: Int = 0,
    val itemsRemaining: Int = 0,
    val editable: Boolean = false,
)

data class EmploymentDashboard(
    val employmentId: String,
    val role: String,
    val status: String,
    val concert: DashboardConcert,
    val tickets: DashboardCounts? = null,
    val accessList: DashboardCounts? = null,
    val merch: MerchStats? = null,
    val rider: DashboardRiderSummary? = null,
)

data class EmploymentGuide(
    val id: String,
    val role: String,
    val title: String,
    val content: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)
