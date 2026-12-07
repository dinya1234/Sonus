package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.Employment
import gng.android.domain.model.User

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
