package gng.android.data.repository

import gng.android.core.auth.SessionManager
import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.UpdateProfileRequestDto
import gng.android.data.remote.toDomain
import gng.android.domain.model.Employment
import gng.android.domain.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_AVATAR_BYTES = 10L * 1024 * 1024

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val sessionManager: SessionManager,
    private val errorMapper: ErrorMapper,
    private val fileReader: AttachmentFileReader,
) : ProfileRepository {

    override suspend fun getProfile(): ApiResult<User> =
        safeApiCall(errorMapper) { api.getMe().toDomain() }

    override suspend fun updateProfile(
        firstName: String,
        lastName: String,
        phone: String?,
        avatarUrl: String?,
    ): ApiResult<User> = safeApiCall(errorMapper) {
        val user = api.updateMe(
            UpdateProfileRequestDto(
                firstName = firstName.trim(),
                lastName = lastName.trim(),
                phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                avatarUrl = externalAvatarUrl(avatarUrl),
            ),
        ).toDomain()
        sessionManager.onUserLoaded(user)
        user
    }

    override suspend fun getEmployments(): ApiResult<List<Employment>> =
        safeApiCall(errorMapper) {
            api.getMyEmployments().map { it.toDomain() }
        }

    override suspend fun uploadAvatar(uri: String): ApiResult<User> =
        safeApiCall(errorMapper) {
            val bytes = withContext(Dispatchers.IO) {
                fileReader.read(uri, MAX_AVATAR_BYTES)
            }
            val part = MultipartBody.Part.createFormData(
                "file",
                "avatar",
                bytes.toRequestBody("application/octet-stream".toMediaTypeOrNull()),
            )
            val user = api.uploadAvatar(part).toDomain()
            sessionManager.onUserLoaded(user)
            user
        }

    override suspend fun deleteAvatar(): ApiResult<User> =
        safeApiCall(errorMapper) {
            api.deleteAvatar()
            val user = api.getMe().toDomain()
            sessionManager.onUserLoaded(user)
            user
        }

    private fun externalAvatarUrl(value: String?): String? {
        val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (url.startsWith("/api/v1/users/") && url.endsWith("/avatar")) return null
        return url
    }
}
