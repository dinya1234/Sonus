package sonus.project.config;

import sonus.project.security.InMemoryLoginAttemptStore;
import sonus.project.security.LoginAttemptStore;
import sonus.project.security.RedisLoginAttemptStore;
import sonus.project.service.LocalPresenceState;
import sonus.project.service.PresenceState;
import sonus.project.service.RedisPresenceState;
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
