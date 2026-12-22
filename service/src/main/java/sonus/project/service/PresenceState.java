package sonus.project.service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface PresenceState {

    boolean connect(String sessionId, UUID userId);

    Optional<UUID> disconnect(String sessionId);

    default Optional<UUID> userIdForSession(String sessionId) {
        return Optional.empty();
    }

    boolean isOnline(UUID userId);

    Instant lastSeen(UUID userId);

    void markOffline(UUID userId, Instant at);

    void setTyping(UUID chatId, UUID userId, boolean typing, Instant at);

    boolean isTyping(UUID chatId, UUID userId);

    Map<TypingKey, Instant> activeTyping();

    void removeTyping(TypingKey key);

    default void touch(String sessionId, Instant at) {
    }

    default Collection<UUID> reapSessions() {
        return List.of();
    }
}
