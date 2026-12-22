package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class UserResponseDto(
    val id: String,
    val email: String,
    val firstName: String,
    val lastName: String,
    val phone: String? = null,
    val avatarUrl: String? = null,
    val isManager: Boolean = false,
    val isAdmin: Boolean = false,
    val isBlocked: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class UserSummaryDto(
    val id: String,
    val email: String? = null,
    val firstName: String,
    val lastName: String,

    val avatarUrl: String? = null,
)

@Serializable
data class UpdateProfileRequestDto(
    val firstName: String,
    val lastName: String,
    val phone: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class BooleanFlagRequest(
    val value: Boolean,
)

@Serializable
data class CreateUserRequestDto(
    val email: String,
    val password: String,
    val firstName: String,
    val lastName: String,
    val phone: String? = null,
    val manager: Boolean = false,
)

@Serializable
data class DeviceTokenRequestDto(
    val token: String,
    val platform: String,
    val deviceId: String? = null,
    val appVersion: String? = null,
)

@Serializable
data class DeviceTokenResponseDto(
    val id: String,
    val platform: String,
    val deviceId: String? = null,
    val appVersion: String? = null,
    val lastUsedAt: String? = null,
    val createdAt: String? = null,
)
