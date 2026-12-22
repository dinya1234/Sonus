package sonus.project.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryLoginAttemptStore implements LoginAttemptStore {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    @Override
    public Attempt register(String key, Duration window, Instant now) {
        cleanupExpired(now);
        AttemptWindow current = attempts.compute(key, (ignored, value) -> {
            if (value == null || !value.resetAt().isAfter(now)) {
                return new AttemptWindow(1, now.plus(window));
            }
            return new AttemptWindow(value.count() + 1, value.resetAt());
        });
        return new Attempt(current.count(), current.resetAt());
    }

    @Override
    public void rollback(String key, Instant now) {
        attempts.computeIfPresent(key, (ignored, value) -> {
            if (value.count() <= 1 || !value.resetAt().isAfter(now)) {
                return null;
            }
            return new AttemptWindow(value.count() - 1, value.resetAt());
        });
    }

    private void cleanupExpired(Instant now) {
        if (attempts.size() > CLEANUP_THRESHOLD) {
            attempts.entrySet().removeIf(entry -> !entry.getValue().resetAt().isAfter(now));
        }
    }

    private record AttemptWindow(int count, Instant resetAt) {
    }
}
