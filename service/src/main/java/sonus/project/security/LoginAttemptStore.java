package sonus.project.security;

import java.time.Duration;
import java.time.Instant;

public interface LoginAttemptStore {

    Attempt register(String key, Duration window, Instant now);

    default void rollback(String key, Instant now) {
    }

    record Attempt(int count, Instant resetAt) {
    }
}
