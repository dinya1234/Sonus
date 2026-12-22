package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.BooleanFlagRequest
import sonus.android.data.remote.dto.CreateUserRequestDto
import sonus.android.data.remote.toChatPage
import sonus.android.data.remote.toConcertPage
import sonus.android.data.remote.toDomain
import sonus.android.data.remote.toMessagePage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ConcertPage
import sonus.android.domain.model.MessagePage
import sonus.android.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val api: SonusApi,
    private val errorMapper: ErrorMapper,
) : AdminRepository {

    override suspend fun getUsers(): ApiResult<List<User>> = safeApiCall(errorMapper) {
        api.getAdminUsers().map { it.toDomain() }
    }

    override suspend fun createUser(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phone: String?,
        manager: Boolean,
    ): ApiResult<User> = safeApiCall(errorMapper) {
        api.createAdminUser(
            CreateUserRequestDto(
                email = email.trim(),
                password = password,
                firstName = firstName.trim(),
                lastName = lastName.trim(),
                phone = phone?.trim()?.takeIf { it.isNotBlank() },
                manager = manager,
            ),
        ).toDomain()
    }

    override suspend fun setManager(userId: String, value: Boolean): ApiResult<User> =
        safeApiCall(errorMapper) {
            api.setManager(userId, BooleanFlagRequest(value)).toDomain()
        }

    override suspend fun setBlocked(userId: String, value: Boolean): ApiResult<User> =
        safeApiCall(errorMapper) {
            api.setBlocked(userId, BooleanFlagRequest(value)).toDomain()
        }

    override suspend fun deleteUser(userId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteAdminUser(userId)
            Unit
        }

    override suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage> =
        safeApiCall(errorMapper) {
            api.getAdminConcerts(page = page, size = size).toConcertPage()
        }

    override suspend fun deleteConcert(concertId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteConcert(concertId)
            Unit
        }

    override suspend fun getChats(page: Int, size: Int): ApiResult<ChatPage> =
        safeApiCall(errorMapper) {
            api.getAdminChats(page = page, size = size).toChatPage()
        }

    override suspend fun searchChats(query: String, page: Int, size: Int): ApiResult<ChatPage> =
        safeApiCall(errorMapper) {
            api.searchAdminChats(query = query.trim(), page = page, size = size).toChatPage()
        }

    override suspend fun getMessages(
        chatId: String,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage> = safeApiCall(errorMapper) {
        api.getAdminMessages(chatId = chatId, page = page, size = size).toMessagePage()
    }

    override suspend fun searchMessages(
        query: String,
        chatId: String?,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage> = safeApiCall(errorMapper) {
        api.searchAdminMessages(
            query = query.trim(),
            chatId = chatId?.takeIf { it.isNotBlank() },
            page = page,
            size = size,
        ).toMessagePage()
    }
}
