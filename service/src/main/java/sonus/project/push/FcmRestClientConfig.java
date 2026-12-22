package sonus.project.push;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "app.push", name = "enabled", havingValue = "true")
public class FcmRestClientConfig {

    @Bean
    RestClientCustomizer fcmRestClientCustomizer(PushProperties properties) {
        return builder -> builder.requestFactory(
                FcmAccessTokenProvider.requestFactory(properties.sendTimeoutMs())
        );
    }
}
