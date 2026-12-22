package sonus.project.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisPresenceStateTest {

    private static final long SESSION_TTL_MS = 15 * 60 * 1000L;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> values;

    @Mock
    private SetOperations<String, String> sets;

    @Mock
    private HashOperations<String, Object, Object> hashes;

    @Mock
    private Cursor<String> sessionKeys;

    @Mock
    private Cursor<String> userSets;

    private RedisPresenceState state;
    private UUID userId;

    @BeforeEach
    void setUp() {
        state = new RedisPresenceState(redis, SESSION_TTL_MS, 30_000L);
        userId = UUID.randomUUID();
        lenient().when(redis.opsForValue()).thenReturn(values);
        lenient().when(redis.opsForSet()).thenReturn(sets);
        lenient().when(redis.opsForHash()).thenReturn(hashes);
    }

    @Test
    void connectAssignsTtlToSessionAndUserSet() {
        when(values.getAndSet("sonus:presence:session:session-1", userId.toString()))
                .thenReturn(null);
        when(sets.add("sonus:presence:sessions:" + userId, "session-1")).thenReturn(1L);

        assertThat(state.connect("session-1", userId)).isTrue();

        verify(redis).expire("sonus:presence:session:session-1", Duration.ofMinutes(15));
        verify(redis).expire("sonus:presence:sessions:" + userId, Duration.ofMinutes(30));
    }

    @Test
    void connectRestoresSessionKeyIfReaperRemovedIt() {
        when(values.getAndSet("sonus:presence:session:session-1", userId.toString()))
                .thenReturn(null);
        when(sets.add("sonus:presence:sessions:" + userId, "session-1")).thenReturn(1L);
        when(redis.hasKey("sonus:presence:session:session-1")).thenReturn(false);

        state.connect("session-1", userId);

        verify(values).set("sonus:presence:session:session-1", userId.toString(), Duration.ofMinutes(15));
    }

    @Test
    void activityRefreshesSessionTtl() {
        when(values.get("sonus:presence:session:session-1")).thenReturn(userId.toString());

        state.touch("session-1", Instant.now());

        verify(redis).expire("sonus:presence:session:session-1", Duration.ofMinutes(15));
        verify(redis).expire("sonus:presence:sessions:" + userId, Duration.ofMinutes(30));
    }

    @Test
    void typingHashGetsTtl() {
        UUID chatId = UUID.randomUUID();

        state.setTyping(chatId, userId, true, Instant.now());

        verify(redis).expire("sonus:presence:typing:" + chatId, Duration.ofSeconds(30));
    }

    @Test
    void reaperReportsUserWhoseSessionsAllExpired() {
        String sessionsKey = "sonus:presence:sessions:" + userId;
        mockScans();
        emptyScan(sessionKeys);
        nonEmptyScan(userSets, sessionsKey);
        when(sets.members(sessionsKey)).thenReturn(Set.of("dead"));
        when(redis.hasKey("sonus:presence:session:dead")).thenReturn(false);
        when(sets.remove(sessionsKey, "dead")).thenReturn(1L);
        when(sets.size(sessionsKey)).thenReturn(0L);

        assertThat(state.reapSessions()).containsExactly(userId);

        verify(redis).delete(sessionsKey);
    }

    @Test
    void reaperKeepsUserWithLiveSession() {
        String sessionsKey = "sonus:presence:sessions:" + userId;
        mockScans();
        emptyScan(sessionKeys);
        nonEmptyScan(userSets, sessionsKey);
        when(sets.members(sessionsKey)).thenReturn(Set.of("dead", "live"));
        when(redis.hasKey("sonus:presence:session:dead")).thenReturn(false);
        when(redis.hasKey("sonus:presence:session:live")).thenReturn(true);
        when(sets.remove(sessionsKey, "dead")).thenReturn(1L);
        when(sets.size(sessionsKey)).thenReturn(1L);

        assertThat(state.reapSessions()).isEmpty();

        verify(redis).expire(sessionsKey, Duration.ofMinutes(30));
    }

    @Test
    void reaperDeletesSessionKeyWithoutUserSet() {
        String orphanKey = "sonus:presence:session:ghost";
        mockScans();
        nonEmptyScan(sessionKeys, orphanKey);
        emptyScan(userSets);
        when(values.get(orphanKey)).thenReturn(userId.toString());
        when(sets.isMember("sonus:presence:sessions:" + userId, "ghost")).thenReturn(false);

        state.reapSessions();

        verify(redis).delete(orphanKey);
    }

    private void emptyScan(Cursor<String> cursor) {
        when(cursor.hasNext()).thenReturn(false);
    }

    private void mockScans() {
        when(redis.scan(any(ScanOptions.class))).thenReturn(sessionKeys, userSets);
    }

    private void nonEmptyScan(Cursor<String> cursor, String key) {
        when(cursor.hasNext()).thenReturn(true, false);
        when(cursor.next()).thenReturn(key);
    }
}
