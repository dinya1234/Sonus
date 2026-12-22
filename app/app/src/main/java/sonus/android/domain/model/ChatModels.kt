package sonus.android.domain.model

data class ChatConcert(
    val id: String,
    val title: String,
    val city: String,
    val venue: String,
    val startsAt: String,
    val status: String,
)

data class ChatSummary(
    val id: String,
    val type: String,
    val title: String?,
    val description: String?,
    val concert: ChatConcert?,
    val createdBy: DirectoryUser?,
    val members: List<DirectoryUser> = emptyList(),
    val lastMessage: ChatMessage?,
    val unreadCount: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

data class ChatAttachment(
    val id: String,
    val fileName: String,
    val contentType: String,
    val sizeBytes: Long,
    val url: String,
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val sender: DirectoryUser,
    val text: String,
    val attachments: List<ChatAttachment> = emptyList(),
    val editedAt: String? = null,
    val createdAt: String,
    val updatedAt: String? = null,
)

data class ChatPage(
    val items: List<ChatSummary> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)

data class MessagePage(
    val items: List<ChatMessage> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)
