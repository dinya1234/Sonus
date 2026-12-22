package sonus.project.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisPresenceState implements PresenceState {

    private static final String SESSIONS = "sonus:presence:sessions:";
    private static final String SESSION = "sonus:presence:session:";
    private static final String LAST_SEEN = "sonus:presence:last-seen:";
    private static final String TYPING = "sonus:presence:typing:";

    private final StringRedisTemplate redis;
    private final Duration sessionTtl;
    private final Duration sessionsSetTtl;
    private final Duration typingTtl;

    public RedisPresenceState(
            StringRedisTemplate redis,
            @Value("${app.presence.session-ttl-ms:900000}") long sessionTtlMs,
            @Value("${app.presence.typing-ttl-ms:30000}") long typingTtlMs
    ) {
        this.redis = redis;
        this.sessionTtl = Duration.ofMillis(Math.max(1, sessionTtlMs));
                        this.sessionsSetTtl = this.sessionTtl.multipliedBy(2);
        this.typingTtl = Duration.ofMillis(Math.max(1, typingTtlMs));
    }

    @Override
    public boolean connect(String sessionId, UUID userId) {
        String previous = redis.opsForValue().getAndSet(SESSION + sessionId, userId.toString());
                        redis.expire(SESSION + sessionId, sessionTtl);
        if (previous != null && !previous.equals(userId.toString())) {
            try {
                removeSessionFrom(UUID.fromString(previous), sessionId);
            } catch (IllegalArgumentException ignored) {
                            }
        }

        String sessionsKey = SESSIONS + userId;
        Long added = redis.opsForSet().add(sessionsKey, sessionId);
        redis.expire(sessionsKey, sessionsSetTtl);
                        if (!Boolean.TRUE.equals(redis.hasKey(SESSION + sessionId))) {
            redis.opsForValue().set(SESSION + sessionId, userId.toString(), sessionTtl);
        }
        return added != null && added > 0;
    }

    @Override
    public Optional<UUID> disconnect(String sessionId) {
        String value = redis.opsForValue().getAndDelete(SESSION + sessionId);
        if (value == null) {
            return Optional.empty();
        }
        try {
            UUID userId = UUID.fromString(value);
            return removeSessionFrom(userId, sessionId) ? Optional.of(userId) : Optional.empty();
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<UUID> userIdForSession(String sessionId) {
        String value = redis.opsForValue().get(SESSION + sessionId);
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    @Override
    public void touch(String sessionId, Instant at) {
        if (sessionId == null) {
            return;
        }
        String key = SESSION + sessionId;
        String value = redis.opsForValue().get(key);
        if (value == null) {
            return;
        }
        redis.expire(key, sessionTtl);
        try {
            redis.expire(SESSIONS + UUID.fromString(value), sessionsSetTtl);
        } catch (IllegalArgumentException ignored) {
                    }
    }

    @Override
    public Collection<UUID> reapSessions() {
        removeOrphanSessionKeys();
        List<UUID> offline = new ArrayList<>();
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(SESSIONS + "*")
                .count(100)
                .build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                UUID userId = parseUserId(key, SESSIONS);
                if (userId == null) {
                    redis.delete(key);
                    continue;
                }
                java.util.Set<String> sessions = redis.opsForSet().members(key);
                if (sessions == null || sessions.isEmpty()) {
                    redis.delete(key);
                    offline.add(userId);
                    continue;
                }
                for (String sessionId : sessions) {
                    if (!Boolean.TRUE.equals(redis.hasKey(SESSION + sessionId))) {
                        redis.opsForSet().remove(key, sessionId);
                    }
                }
                Long size = redis.opsForSet().size(key);
                if (size == null || size == 0) {
                    redis.delete(key);
                    offline.add(userId);
                } else {
                    redis.expire(key, sessionsSetTtl);
                }
            }
        }
        return offline;
    }

    @Override
    public boolean isOnline(UUID userId) {
        Long size = redis.opsForSet().size(SESSIONS + userId);
        return size != null && size > 0;
    }

    @Override
    public Instant lastSeen(UUID userId) {
        String value = redis.opsForValue().get(LAST_SEEN + userId);
        if (value == null) {
            return null;
        }
        try {
            return Instant.ofEpochMilli(Long.parseLong(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    public void markOffline(UUID userId, Instant at) {
        redis.opsForValue().set(LAST_SEEN + userId, String.valueOf(at.toEpochMilli()));
    }

    @Override
    public void setTyping(UUID chatId, UUID userId, boolean typing, Instant at) {
        String key = TYPING + chatId;
        if (typing) {
            redis.opsForHash().put(key, userId.toString(), String.valueOf(at.toEpochMilli()));
            redis.expire(key, typingTtl);
        } else {
            redis.opsForHash().delete(key, userId.toString());
            Long size = redis.opsForHash().size(key);
            if (size == null || size == 0) {
                redis.delete(key);
            }
        }
    }

    @Override
    public boolean isTyping(UUID chatId, UUID userId) {
        Boolean present = redis.opsForHash().hasKey(TYPING + chatId, userId.toString());
        return Boolean.TRUE.equals(present);
    }

    @Override
    public Map<TypingKey, Instant> activeTyping() {
        Map<TypingKey, Instant> result = new HashMap<>();
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(TYPING + "*")
                .count(100)
                .build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                UUID chatId = parseUserId(key, TYPING);
                if (chatId == null) {
                    continue;
                }
                Map<Object, Object> fields = redis.opsForHash().entries(key);
                fields.forEach((field, value) -> {
                    try {
                        UUID userId = UUID.fromString(String.valueOf(field));
                        result.put(
                                new TypingKey(chatId, userId),
                                Instant.ofEpochMilli(Long.parseLong(String.valueOf(value)))
                        );
                    } catch (IllegalArgumentException ignored) {
                                            }
                });
            }
        }
        return result;
    }

    @Override
    public void removeTyping(TypingKey key) {
        setTyping(key.chatId(), key.userId(), false, Instant.now());
    }

    private boolean removeSessionFrom(UUID userId, String sessionId) {
        String key = SESSIONS + userId;
        Long removed = redis.opsForSet().remove(key, sessionId);
        if (removed == null || removed == 0) {
            return false;
        }
        Long size = redis.opsForSet().size(key);
        if (size != null && size > 0) {
            redis.expire(key, sessionsSetTtl);
            return false;
        }
        redis.delete(key);
        return true;
    }

    private void removeOrphanSessionKeys() {
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(SESSION + "*")
                .count(100)
                .build())) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                String value = redis.opsForValue().get(key);
                UUID userId = parseUserId(value);
                if (userId == null) {
                    if (value != null) {
                        redis.delete(key);
                    }
                    continue;
                }
                Boolean member = redis.opsForSet().isMember(SESSIONS + userId, key.substring(SESSION.length()));
                if (!Boolean.TRUE.equals(member)) {
                    redis.delete(key);
                }
            }
        }
    }

    private UUID parseUserId(String key, String prefix) {
        if (key == null || !key.startsWith(prefix)) {
            return null;
        }
        return parseUserId(key.substring(prefix.length()));
    }

    private UUID parseUserId(String value) {
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
