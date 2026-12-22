package sonus.project.service;

import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatRealtimeListenerTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Test
    void eventIsSentToChatTopic() {
        ChatRealtimeListener listener = new ChatRealtimeListener(messagingTemplate);
        UUID chatId = UUID.randomUUID();
        ChatEventResponse event = ChatEventResponse.messageDeleted(
                chatId,
                UUID.randomUUID()
        );

        listener.onChatEvent(event);

        verify(messagingTemplate).convertAndSend("/topic/chats/" + chatId, event);
    }

    @Test
    void typingEventIsSentToChatTopic() {
        ChatRealtimeListener listener = new ChatRealtimeListener(messagingTemplate);
        UUID chatId = UUID.randomUUID();
        ChatTypingEventResponse event = ChatTypingEventResponse.started(
                chatId,
                UUID.randomUUID(),
                java.time.Instant.now()
        );

        listener.onTypingEvent(event);

        verify(messagingTemplate).convertAndSend("/topic/chats/" + chatId, event);
    }

    @Test
    void presenceEventIsSentToChatTopic() {
        ChatRealtimeListener listener = new ChatRealtimeListener(messagingTemplate);
        UUID chatId = UUID.randomUUID();
        UserPresenceEventResponse event = UserPresenceEventResponse.online(
                chatId,
                UUID.randomUUID(),
                java.time.Instant.now()
        );

        listener.onPresenceEvent(event);

        verify(messagingTemplate).convertAndSend("/topic/chats/" + chatId, event);
    }
}
