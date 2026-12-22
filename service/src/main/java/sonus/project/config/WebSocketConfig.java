package sonus.project.config;

import sonus.project.security.StompAuthChannelInterceptor;
import sonus.project.security.StompOutboundAuthorizationInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor authChannelInterceptor;
    private final StompOutboundAuthorizationInterceptor outboundAuthorizationInterceptor;
    private final String allowedOriginPatterns;

    public WebSocketConfig(
            StompAuthChannelInterceptor authChannelInterceptor,
            StompOutboundAuthorizationInterceptor outboundAuthorizationInterceptor,
            @Value("${app.websocket.allowed-origin-patterns:}") String allowedOriginPatterns
    ) {
        this.authChannelInterceptor = authChannelInterceptor;
        this.outboundAuthorizationInterceptor = outboundAuthorizationInterceptor;
        this.allowedOriginPatterns = allowedOriginPatterns;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        var registration = registry.addEndpoint("/ws");

                                String[] patterns = Arrays.stream(allowedOriginPatterns.split(","))
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .toArray(String[]::new);
        if (patterns.length > 0) {
            registration.setAllowedOriginPatterns(patterns);
        }
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authChannelInterceptor);
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(outboundAuthorizationInterceptor);
    }
}
