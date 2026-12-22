package sonus.android.domain.model

data class TicketScanResult(
    val ticketId: String,
    val number: String,
    val used: Boolean,
    val usedAt: String? = null,
    val scannedBy: DirectoryUser? = null,
)
