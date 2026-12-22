package sonus.project.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisLoginAttemptStore implements LoginAttemptStore {

    private static final String KEY_PREFIX = "sonus:login-attempts:";

    private static final RedisScript<String> REGISTER_SCRIPT = new DefaultRedisScript<>(
            """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            local ttl = redis.call('PTTL', KEYS[1])
            return current .. ':' .. ttl
            """,
            String.class
    );

    private static final RedisScript<String> ROLLBACK_SCRIPT = new DefaultRedisScript<>(
            """
            local current = redis.call('DECR', KEYS[1])
            if current <= 0 then
                redis.call('DEL', KEYS[1])
            end
            return current
            """,
            String.class
    );

    private final StringRedisTemplate redisTemplate;

    public RedisLoginAttemptStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Attempt register(String key, Duration window, Instant now) {
        String result = redisTemplate.execute(
                REGISTER_SCRIPT,
                List.of(KEY_PREFIX + key),
                String.valueOf(window.toMillis())
        );
        if (result == null) {
                                    throw new IllegalStateException("Redis недоступен для лимита входа");
        }

        String[] parts = result.split(":", -1);
        int count = Integer.parseInt(parts[0]);
        long ttlMillis = parts.length > 1 ? Long.parseLong(parts[1]) : window.toMillis();
        return new Attempt(count, now.plusMillis(Math.max(1, ttlMillis)));
    }

    @Override
    public void rollback(String key, Instant now) {
        redisTemplate.execute(ROLLBACK_SCRIPT, List.of(KEY_PREFIX + key));
    }
}
