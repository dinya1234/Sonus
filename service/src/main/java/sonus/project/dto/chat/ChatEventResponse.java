package sonus.project.dto.chat;

import java.util.UUID;

public record ChatEventResponse(
        ChatEventType type,
        UUID chatId,
        UUID messageId,
        UUID userId,
        MessageResponse message
) {

    public static ChatEventResponse messageCreated(UUID chatId, MessageResponse message) {
        return new ChatEventResponse(
                ChatEventType.MESSAGE_CREATED,
                chatId,
                message.id(),
                null,
                message
        );
    }

    public static ChatEventResponse messageUpdated(UUID chatId, MessageResponse message) {
        return new ChatEventResponse(
                ChatEventType.MESSAGE_UPDATED,
                chatId,
                message.id(),
                null,
                message
        );
    }

    public static ChatEventResponse messageDeleted(UUID chatId, UUID messageId) {
        return new ChatEventResponse(
                ChatEventType.MESSAGE_DELETED,
                chatId,
                messageId,
                null,
                null
        );
    }

    public static ChatEventResponse chatRead(UUID chatId, UUID userId) {
        return new ChatEventResponse(
                ChatEventType.CHAT_READ,
                chatId,
                null,
                userId,
                null
        );
    }
}
