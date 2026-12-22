package sonus.project.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import sonus.project.service.RedisChatEventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@Configuration
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisRealtimeConfig {

    private static final Logger log = LoggerFactory.getLogger(RedisRealtimeConfig.class);

    @Bean
    public RedisMessageListenerContainer chatEventContainer(
            RedisConnectionFactory connectionFactory,
            SimpMessagingTemplate messagingTemplate,
            ObjectMapper objectMapper
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener((message, pattern) -> {
            try {
                RedisChatEventEnvelope envelope = objectMapper.readValue(
                        message.getBody(), RedisChatEventEnvelope.class
                );
                Object event = switch (envelope.type()) {
                    case "CHAT" -> objectMapper.readValue(envelope.payload(), ChatEventResponse.class);
                    case "TYPING" -> objectMapper.readValue(envelope.payload(), ChatTypingEventResponse.class);
                    case "PRESENCE" -> objectMapper.readValue(envelope.payload(), UserPresenceEventResponse.class);
                    default -> null;
                };
                if (event != null) {
                    messagingTemplate.convertAndSend("/topic/chats/" + envelope.chatId(), event);
                }
            } catch (Exception exception) {
                log.warn("Не удалось доставить событие чата из Redis", exception);
            }
        }, new ChannelTopic("sonus:chat-events"));
        return container;
    }
}
