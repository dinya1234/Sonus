package gng.project.config;

import gng.project.security.InMemoryLoginAttemptStore;
import gng.project.security.LoginAttemptStore;
import gng.project.security.RedisLoginAttemptStore;
import gng.project.service.LocalPresenceState;
import gng.project.service.PresenceState;
import gng.project.service.RedisPresenceState;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RedisSelectionTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(
                    InMemoryLoginAttemptStore.class,
                    RedisLoginAttemptStore.class,
                    LocalPresenceState.class,
                    RedisPresenceState.class
            )
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class));

    @Test
    void localStateIsUsedByDefault() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(LoginAttemptStore.class);
            assertThat(context).hasSingleBean(InMemoryLoginAttemptStore.class);
            assertThat(context).doesNotHaveBean(RedisLoginAttemptStore.class);
            assertThat(context).hasSingleBean(PresenceState.class);
            assertThat(context).hasSingleBean(LocalPresenceState.class);
            assertThat(context).doesNotHaveBean(RedisPresenceState.class);
        });
    }

    @Test
    void redisIsUsedWhenEnabled() {
        runner.withPropertyValues("app.redis.enabled=true").run(context -> {
            assertThat(context).hasSingleBean(LoginAttemptStore.class);
            assertThat(context).hasSingleBean(RedisLoginAttemptStore.class);
            assertThat(context).doesNotHaveBean(InMemoryLoginAttemptStore.class);
            assertThat(context).hasSingleBean(PresenceState.class);
            assertThat(context).hasSingleBean(RedisPresenceState.class);
            assertThat(context).doesNotHaveBean(LocalPresenceState.class);
        });
    }
}
