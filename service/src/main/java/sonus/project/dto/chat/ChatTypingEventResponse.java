package sonus.project.dto.chat;

import java.time.Instant;
import java.util.UUID;

public record ChatTypingEventResponse(
        ChatEventType type,
        UUID chatId,
        UUID userId,
        Instant at
) {

    public static ChatTypingEventResponse started(UUID chatId, UUID userId, Instant at) {
        return new ChatTypingEventResponse(ChatEventType.TYPING_STARTED, chatId, userId, at);
    }

    public static ChatTypingEventResponse stopped(UUID chatId, UUID userId, Instant at) {
        return new ChatTypingEventResponse(ChatEventType.TYPING_STOPPED, chatId, userId, at);
    }
}
