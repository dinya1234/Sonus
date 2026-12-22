package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ChatResponseDto(
    val id: String,
    val type: String,
    val title: String? = null,
    val description: String? = null,
    val concert: ConcertSummaryDto? = null,
    val createdBy: UserSummaryDto? = null,
    val members: List<UserSummaryDto> = emptyList(),
    val createdAt: String? = null,
    val updatedAt: String? = null,

    val lastMessage: MessageResponseDto? = null,
    val unreadCount: Int = 0,
)

@Serializable
data class CreateChatRequestDto(
    val type: String,
    val title: String? = null,
    val description: String? = null,
    val concertId: String? = null,
    val peerUserId: String? = null,
    val participantIds: List<String>? = null,
)

@Serializable
data class UpdateChatRequestDto(
    val title: String? = null,
    val description: String? = null,

    val participantIds: List<String>? = null,
)

@Serializable
data class SendMessageRequestDto(
    val text: String,
)

@Serializable
data class UpdateMessageRequestDto(
    val text: String,
)

@Serializable
data class AttachmentResponseDto(
    val id: String,
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long,
    val url: String,
)

@Serializable
data class MessageResponseDto(
    val id: String,
    val chatId: String,
    val sender: UserSummaryDto,
    val text: String? = null,
    val attachments: List<AttachmentResponseDto> = emptyList(),
    val editedAt: String? = null,
    val createdAt: String,
    val updatedAt: String? = null,
)

@Serializable
data class MessagePageResponseDto(
    val items: List<MessageResponseDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 50,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)

@Serializable
data class TypingRequestDto(
    val typing: Boolean,
)

@Serializable
data class UserPresenceResponseDto(
    val userId: String,
    val online: Boolean,
    val lastSeen: String? = null,
)

@Serializable
data class ChatEventDto(
    val type: String,
    val chatId: String? = null,
    val messageId: String? = null,
    val userId: String? = null,
    val message: MessageResponseDto? = null,
    val at: String? = null,
    val online: Boolean? = null,
)
