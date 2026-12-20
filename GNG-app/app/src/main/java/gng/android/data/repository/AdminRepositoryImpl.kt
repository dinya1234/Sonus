package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.BooleanFlagRequest
import gng.android.data.remote.dto.CreateUserRequestDto
import gng.android.data.remote.toChatPage
import gng.android.data.remote.toConcertPage
import gng.android.data.remote.toDomain
import gng.android.data.remote.toMessagePage
import gng.android.domain.model.ChatPage
import gng.android.domain.model.ConcertPage
import gng.android.domain.model.MessagePage
import gng.android.domain.model.User
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val api: GngApi,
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
