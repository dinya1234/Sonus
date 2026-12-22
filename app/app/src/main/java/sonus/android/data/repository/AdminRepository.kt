package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ConcertPage
import sonus.android.domain.model.MessagePage
import sonus.android.domain.model.User

interface AdminRepository {

    suspend fun getUsers(): ApiResult<List<User>>

    suspend fun createUser(
        email: String,
        password: String,
        firstName: String,
        lastName: String,
        phone: String?,
        manager: Boolean,
    ): ApiResult<User>

    suspend fun setManager(userId: String, value: Boolean): ApiResult<User>

    suspend fun setBlocked(userId: String, value: Boolean): ApiResult<User>

    suspend fun deleteUser(userId: String): ApiResult<Unit>

    suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage>

    suspend fun deleteConcert(concertId: String): ApiResult<Unit>

    suspend fun getChats(page: Int, size: Int): ApiResult<ChatPage>

    suspend fun searchChats(query: String, page: Int, size: Int): ApiResult<ChatPage>

    suspend fun getMessages(chatId: String, page: Int, size: Int): ApiResult<MessagePage>

    suspend fun searchMessages(
        query: String,
        chatId: String?,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage>
}
