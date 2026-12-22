package sonus.project.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
public class LocalPresenceState implements PresenceState {

    private final Map<UUID, Set<String>> sessionsByUser = new ConcurrentHashMap<>();
    private final Map<String, UUID> usersBySession = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastSeenByUser = new ConcurrentHashMap<>();
    private final Map<TypingKey, Instant> activeTyping = new ConcurrentHashMap<>();

    @Override
    public boolean connect(String sessionId, UUID userId) {
        UUID previousUser = usersBySession.put(sessionId, userId);
        if (previousUser != null && !previousUser.equals(userId)) {
            removeSession(sessionId, previousUser);
        }

        Set<String> sessions = sessionsByUser.computeIfAbsent(
                userId,
                ignored -> ConcurrentHashMap.newKeySet()
        );
        synchronized (sessions) {
            boolean first = sessions.isEmpty();
            sessions.add(sessionId);
            return first;
        }
    }

    @Override
    public Optional<UUID> disconnect(String sessionId) {
        UUID userId = usersBySession.remove(sessionId);
        if (userId == null) {
            return Optional.empty();
        }
        return removeSession(sessionId, userId) ? Optional.of(userId) : Optional.empty();
    }

    @Override
    public Optional<UUID> userIdForSession(String sessionId) {
        return Optional.ofNullable(usersBySession.get(sessionId));
    }

    @Override
    public boolean isOnline(UUID userId) {
        return sessionsByUser.containsKey(userId);
    }

    @Override
    public Instant lastSeen(UUID userId) {
        return lastSeenByUser.get(userId);
    }

    @Override
    public void markOffline(UUID userId, Instant at) {
        lastSeenByUser.put(userId, at);
    }

    @Override
    public void setTyping(UUID chatId, UUID userId, boolean typing, Instant at) {
        TypingKey key = new TypingKey(chatId, userId);
        if (typing) {
            activeTyping.put(key, at);
        } else {
            activeTyping.remove(key);
        }
    }

    @Override
    public boolean isTyping(UUID chatId, UUID userId) {
        return activeTyping.containsKey(new TypingKey(chatId, userId));
    }

    @Override
    public Map<TypingKey, Instant> activeTyping() {
        return new HashMap<>(activeTyping);
    }

    @Override
    public void removeTyping(TypingKey key) {
        activeTyping.remove(key);
    }

    private boolean removeSession(String sessionId, UUID userId) {
        Set<String> sessions = sessionsByUser.get(userId);
        if (sessions == null) {
            return false;
        }
        boolean becameEmpty;
        synchronized (sessions) {
            sessions.remove(sessionId);
            becameEmpty = sessions.isEmpty();
        }
        return becameEmpty && sessionsByUser.remove(userId, sessions);
    }
}
