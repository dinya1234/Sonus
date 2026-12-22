package sonus.android.domain.model

data class StaffMember(
    val id: String,
    val userId: String,
    val userName: String,
    val email: String? = null,
    val role: String,
    val status: String,
)

data class DirectoryUser(
    val id: String,
    val fullName: String,
    val email: String? = null,
)

data class AccessEntry(
    val id: String,
    val fullName: String,
    val phone: String? = null,
    val note: String? = null,
    val used: Boolean = false,
    val usedAt: String? = null,
    val checkedBy: DirectoryUser? = null,
)

data class TimingEntry(
    val id: String,
    val title: String,
    val description: String? = null,
    val type: String = "OTHER",
    val startsAt: String,
    val endsAt: String? = null,
    val sortOrder: Int = 0,
)

data class TestTicket(
    val concertId: String,
    val ticketId: String,
    val number: String,
    val qrCode: String,
    val concertTitle: String? = null,
    val concertStatus: String? = null,
    val doorsOpenAt: String? = null,
)

data class ConcertStats(
    val concertId: String,
    val ticketsTotal: Int = 0,
    val ticketsScanned: Int = 0,
    val ticketsRemaining: Int = 0,
    val accessListTotal: Int = 0,
    val accessListChecked: Int = 0,
    val accessListRemaining: Int = 0,
)

data class TicketImportResult(
    val concertId: String,
    val imported: Int,
    val skipped: Int,
)

data class TicketRow(
    val number: String,
    val qrCode: String,
)
