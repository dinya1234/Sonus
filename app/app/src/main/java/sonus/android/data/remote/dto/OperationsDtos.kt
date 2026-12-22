package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ScanTicketRequestDto(
    val code: String,
)

@Serializable
data class TicketScanResponseDto(
    val ticketId: String,
    val number: String,
    val used: Boolean,
    val usedAt: String? = null,
    val scannedBy: UserSummaryDto? = null,
)

@Serializable
data class AccessListEntryRequestDto(
    val fullName: String,
    val phone: String? = null,
    val note: String? = null,
)

@Serializable
data class AccessListEntryResponseDto(
    val id: String,
    val fullName: String,
    val phone: String? = null,
    val note: String? = null,
    val used: Boolean = false,
    val usedAt: String? = null,
    val checkedBy: UserSummaryDto? = null,
    val createdBy: UserSummaryDto? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class TimingRequestDto(
    val title: String,
    val description: String? = null,
    val type: String = "OTHER",
    val startsAt: String,
    val endsAt: String? = null,
    val sortOrder: Int = 0,
)

@Serializable
data class TimingResponseDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val type: String = "OTHER",
    val startsAt: String,
    val endsAt: String? = null,
    val sortOrder: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ConcertStatsResponseDto(
    val concertId: String,
    val ticketsTotal: Int = 0,
    val ticketsScanned: Int = 0,
    val ticketsRemaining: Int = 0,
    val accessListTotal: Int = 0,
    val accessListChecked: Int = 0,
    val accessListRemaining: Int = 0,
)

@Serializable
data class TicketImportItemDto(
    val number: String,
    val qrCode: String,
)

@Serializable
data class TicketImportRequestDto(
    val tickets: List<TicketImportItemDto>,
)

@Serializable
data class TicketImportResponseDto(
    val concertId: String,
    val imported: Int,
    val skipped: Int,
)

@Serializable
data class TestTicketResponseDto(
    val concertId: String,
    val ticketId: String,
    val number: String,
    val qrCode: String,
    val concertTitle: String? = null,
    val concertStatus: String? = null,
    val doorsOpenAt: String? = null,
)
