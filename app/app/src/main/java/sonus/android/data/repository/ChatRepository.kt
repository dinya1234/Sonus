package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.CreateChatDraft
import sonus.android.domain.model.DownloadedAttachment
import sonus.android.domain.model.MessagePage
import sonus.android.domain.model.UserPresence

interface ChatRepository {

    suspend fun getChats(page: Int, size: Int): ApiResult<ChatPage>

    suspend fun searchChats(query: String, page: Int, size: Int): ApiResult<ChatPage>

    suspend fun searchMessages(
        query: String,
        chatId: String?,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage>

    suspend fun createChat(draft: CreateChatDraft): ApiResult<ChatSummary>

    suspend fun getChat(chatId: String): ApiResult<ChatSummary>

    suspend fun updateChat(
        chatId: String,
        title: String?,
        description: String?,
        participantIds: List<String>?,
    ): ApiResult<ChatSummary>

    suspend fun deleteChat(chatId: String): ApiResult<Unit>

    suspend fun getMessages(chatId: String, page: Int, size: Int): ApiResult<MessagePage>

    suspend fun sendMessage(chatId: String, text: String): ApiResult<ChatMessage>

    suspend fun sendMessageWithAttachments(
        chatId: String,
        text: String,
        files: List<AttachmentDraft>,
    ): ApiResult<ChatMessage>

    suspend fun updateMessage(
        chatId: String,
        messageId: String,
        text: String,
    ): ApiResult<ChatMessage>

    suspend fun deleteMessage(chatId: String, messageId: String): ApiResult<Unit>

    suspend fun downloadAttachment(
        chatId: String,
        attachmentId: String,
        fileName: String,
        contentType: String,
    ): ApiResult<DownloadedAttachment>

    suspend fun markChatRead(chatId: String): ApiResult<ChatSummary>

    suspend fun sendTyping(chatId: String, typing: Boolean): ApiResult<Unit>

    suspend fun getPresence(chatId: String): ApiResult<List<UserPresence>>
}
