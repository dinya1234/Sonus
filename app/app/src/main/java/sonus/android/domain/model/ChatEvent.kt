package sonus.android.domain.model

sealed interface ChatEvent {

    val chatId: String?

    val at: String?

    data class MessageCreated(
        override val chatId: String,
        val message: ChatMessage,
        override val at: String? = null,
    ) : ChatEvent

    data class MessageUpdated(
        override val chatId: String,
        val message: ChatMessage,
        override val at: String? = null,
    ) : ChatEvent

    data class MessageDeleted(
        override val chatId: String,
        val messageId: String,
        override val at: String? = null,
    ) : ChatEvent

    data class MessageRead(
        override val chatId: String,
        val userId: String,
        val messageId: String? = null,
        override val at: String? = null,
    ) : ChatEvent

    data class TypingStarted(
        override val chatId: String,
        val userId: String,
        override val at: String? = null,
    ) : ChatEvent

    data class TypingStopped(
        override val chatId: String,
        val userId: String,
        override val at: String? = null,
    ) : ChatEvent

    data class UserOnline(
        override val chatId: String?,
        val userId: String,
        override val at: String? = null,
    ) : ChatEvent

    data class UserOffline(
        override val chatId: String?,
        val userId: String,
        override val at: String? = null,
    ) : ChatEvent

    data class MessageNotification(
        override val chatId: String,
        val messageId: String,
        override val at: String? = null,
    ) : ChatEvent
}
