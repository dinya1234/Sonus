package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.CreateChatRequestDto
import sonus.android.data.remote.dto.SendMessageRequestDto
import sonus.android.data.remote.dto.TypingRequestDto
import sonus.android.data.remote.dto.UpdateChatRequestDto
import sonus.android.data.remote.dto.UpdateMessageRequestDto
import sonus.android.data.remote.toChatPage
import sonus.android.data.remote.toDomain
import sonus.android.data.remote.toMessagePage
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.CreateChatDraft
import sonus.android.domain.model.DownloadedAttachment
import sonus.android.domain.model.MessagePage
import sonus.android.domain.model.UserPresence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val api: SonusApi,
    private val errorMapper: ErrorMapper,
    private val fileReader: AttachmentFileReader,
) : ChatRepository {

    override suspend fun getChats(page: Int, size: Int): ApiResult<ChatPage> =
        safeApiCall(errorMapper) { api.getChats(page, size).toChatPage() }

    override suspend fun searchChats(query: String, page: Int, size: Int): ApiResult<ChatPage> =
        safeApiCall(errorMapper) {
            api.searchChats(query.trim(), page, size).toChatPage()
        }

    override suspend fun searchMessages(
        query: String,
        chatId: String?,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage> = safeApiCall(errorMapper) {
        api.searchMessages(
            query = query.trim(),
            chatId = chatId?.takeIf { it.isNotBlank() },
            page = page,
            size = size,
        ).toMessagePage()
    }

    override suspend fun createChat(draft: CreateChatDraft): ApiResult<ChatSummary> =
        safeApiCall(errorMapper) {
            api.createChat(
                CreateChatRequestDto(
                    type = draft.type.trim().uppercase(),
                    title = draft.title?.takeIf { it.isNotBlank() }?.trim(),
                    description = draft.description?.takeIf { it.isNotBlank() }?.trim(),
                    concertId = draft.concertId?.takeIf { it.isNotBlank() }?.trim(),
                    peerUserId = draft.peerUserId?.takeIf { it.isNotBlank() }?.trim(),
                    participantIds = draft.participantIds?.takeIf { it.isNotEmpty() },
                ),
            ).toDomain()
        }

    override suspend fun getChat(chatId: String): ApiResult<ChatSummary> =
        safeApiCall(errorMapper) { api.getChat(chatId).toDomain() }

    override suspend fun updateChat(
        chatId: String,
        title: String?,
        description: String?,
        participantIds: List<String>?,
    ): ApiResult<ChatSummary> = safeApiCall(errorMapper) {
        api.updateChat(
            chatId,
            UpdateChatRequestDto(
                title = title?.trim(),
                description = description?.trim(),
                participantIds = participantIds,
            ),
        ).toDomain()
    }

    override suspend fun deleteChat(chatId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteChat(chatId)
            Unit
        }

    override suspend fun getMessages(
        chatId: String,
        page: Int,
        size: Int,
    ): ApiResult<MessagePage> = safeApiCall(errorMapper) {
        api.getMessages(chatId, page, size).toMessagePage()
    }

    override suspend fun sendMessage(chatId: String, text: String): ApiResult<ChatMessage> =
        safeApiCall(errorMapper) {
            api.sendMessage(chatId, SendMessageRequestDto(text.trim())).toDomain()
        }

    override suspend fun sendMessageWithAttachments(
        chatId: String,
        text: String,
        files: List<AttachmentDraft>,
    ): ApiResult<ChatMessage> = safeApiCall(errorMapper) {
        val parts = files.map { file ->
            val bytes = fileReader.read(file.uri)
            val mediaType = file.contentType?.toMediaTypeOrNull()
                ?: "application/octet-stream".toMediaTypeOrNull()
            MultipartBody.Part.createFormData(
                "files",
                file.fileName,
                bytes.toRequestBody(mediaType),
            )
        }
        api.sendMessageWithAttachments(
            chatId = chatId,
            text = text.trim().toRequestBody("text/plain".toMediaTypeOrNull()),
            files = parts,
        ).toDomain()
    }

    override suspend fun updateMessage(
        chatId: String,
        messageId: String,
        text: String,
    ): ApiResult<ChatMessage> = safeApiCall(errorMapper) {
        api.updateMessage(chatId, messageId, UpdateMessageRequestDto(text.trim())).toDomain()
    }

    override suspend fun deleteMessage(chatId: String, messageId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteMessage(chatId, messageId)
            Unit
        }

    override suspend fun downloadAttachment(
        chatId: String,
        attachmentId: String,
        fileName: String,
        contentType: String,
    ): ApiResult<DownloadedAttachment> = safeApiCall(errorMapper) {
        val body = api.downloadAttachment(chatId, attachmentId)
        val bytes = withContext(Dispatchers.IO) { body.bytes() }
        DownloadedAttachment(
            fileName = fileName,
            contentType = body.contentType()?.toString()?.takeIf { it.isNotBlank() } ?: contentType,
            bytes = bytes,
        )
    }

    override suspend fun markChatRead(chatId: String): ApiResult<ChatSummary> =
        safeApiCall(errorMapper) { api.markChatRead(chatId).toDomain() }

    override suspend fun sendTyping(chatId: String, typing: Boolean): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.sendTyping(chatId, TypingRequestDto(typing))
            Unit
        }

    override suspend fun getPresence(chatId: String): ApiResult<List<UserPresence>> =
        safeApiCall(errorMapper) { api.getChatPresence(chatId).map { it.toDomain() } }
}
