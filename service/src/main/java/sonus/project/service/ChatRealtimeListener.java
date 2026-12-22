package sonus.project.service;

import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "false", matchIfMissing = true)
public class ChatRealtimeListener {

    private final SimpMessagingTemplate messagingTemplate;

    public ChatRealtimeListener(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatEvent(ChatEventResponse event) {
        send(event.chatId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onTypingEvent(ChatTypingEventResponse event) {
        send(event.chatId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onPresenceEvent(UserPresenceEventResponse event) {
        send(event.chatId(), event);
    }

    private void send(UUID chatId, Object event) {
        messagingTemplate.convertAndSend("/topic/chats/" + chatId, event);
    }
}
