package sonus.project.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisChatEventPublisher {

    static final String CHANNEL = "sonus:chat-events";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisChatEventPublisher(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatEvent(ChatEventResponse event) {
        publish("CHAT", event.chatId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTypingEvent(ChatTypingEventResponse event) {
        publish("TYPING", event.chatId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPresenceEvent(UserPresenceEventResponse event) {
        publish("PRESENCE", event.chatId(), event);
    }

    private void publish(String type, UUID chatId, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            String envelope = objectMapper.writeValueAsString(
                    new RedisChatEventEnvelope(type, chatId, payload)
            );
            redis.convertAndSend(CHANNEL, envelope);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Не удалось сериализовать событие чата", exception);
        }
    }
}
