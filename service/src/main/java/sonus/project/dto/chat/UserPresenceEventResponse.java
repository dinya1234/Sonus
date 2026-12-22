package sonus.project.dto.chat;

import java.time.Instant;
import java.util.UUID;

public record UserPresenceEventResponse(
        ChatEventType type,
        UUID chatId,
        UUID userId,
        boolean online,
        Instant at
) {

    public static UserPresenceEventResponse online(UUID chatId, UUID userId, Instant at) {
        return new UserPresenceEventResponse(
                ChatEventType.USER_ONLINE,
                chatId,
                userId,
                true,
                at
        );
    }

    public static UserPresenceEventResponse offline(UUID chatId, UUID userId, Instant at) {
        return new UserPresenceEventResponse(
                ChatEventType.USER_OFFLINE,
                chatId,
                userId,
                false,
                at
        );
    }
}
