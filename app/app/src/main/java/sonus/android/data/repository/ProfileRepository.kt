package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.Employment
import sonus.android.domain.model.User

interface ProfileRepository {
    suspend fun getProfile(): ApiResult<User>

    suspend fun updateProfile(
        firstName: String,
        lastName: String,
        phone: String?,
        avatarUrl: String?,
    ): ApiResult<User>

    suspend fun getEmployments(): ApiResult<List<Employment>>

    suspend fun uploadAvatar(uri: String): ApiResult<User>

    suspend fun deleteAvatar(): ApiResult<User>
}
