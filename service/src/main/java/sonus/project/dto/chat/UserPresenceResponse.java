package sonus.project.dto.chat;

import java.time.Instant;
import java.util.UUID;

public record UserPresenceResponse(
        UUID userId,
        boolean online,
        Instant lastSeen
) {
}
