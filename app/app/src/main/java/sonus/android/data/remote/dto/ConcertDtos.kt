package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ConcertResponseDto(
    val id: String,
    val title: String,
    val description: String? = null,

    val pinnedText: String? = null,
    val contacts: String? = null,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
    val createdBy: UserSummaryDto? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class ConcertSummaryDto(
    val id: String,
    val title: String,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
)

@Serializable
data class ConcertRequestDto(
    val title: String,
    val description: String? = null,
    val city: String,
    val venue: String,
    val startsAt: String,
)

@Serializable
data class ConcertStatusRequestDto(
    val status: String,
)

@Serializable
data class ConcertPinnedInfoRequestDto(
    val pinnedText: String? = null,
    val contacts: String? = null,
)

@Serializable
data class EmploymentResponseDto(
    val id: String,
    val concert: ConcertSummaryDto,
    val user: UserSummaryDto,
    val role: String,
    val status: String,
    val createdAt: String? = null,
)

@Serializable
data class AssignEmploymentRequestDto(
    val userId: String,
    val role: String,
)

@Serializable
data class UpdateEmploymentRoleRequestDto(
    val role: String,
)
