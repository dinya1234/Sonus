package sonus.project.push;

import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.MessageResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.DevicePlatform;
import sonus.project.entity.DeviceToken;
import sonus.project.entity.User;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.DeviceTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PushNotificationListenerTest {

    @Mock
    private ChatMemberRepository chatMemberRepository;

    @Mock
    private DeviceTokenRepository deviceTokenRepository;

    @Mock
    private PushSender pushSender;

    private PushNotificationListener listener;

    @BeforeEach
    void setUp() {
        listener = new PushNotificationListener(
                chatMemberRepository,
                deviceTokenRepository,
                pushSender
        );
    }

    @Test
    void messageCreatedSendsPushToRecipientsExceptAuthor() {
        UUID chatId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User author = user(authorId, false);
        User peer = user(peerId, false);
        ChatRoom chat = new ChatRoom();
        DeviceToken first = token(UUID.randomUUID(), peerId, "token-1");
        DeviceToken second = token(UUID.randomUUID(), peerId, "token-2");

        when(chatMemberRepository.findByChatId(chatId))
                .thenReturn(List.of(member(chat, author), member(chat, peer)));
        when(deviceTokenRepository.findByUserIdIn(List.of(peerId)))
                .thenReturn(List.of(first, second));
        when(pushSender.send(any())).thenReturn(PushSender.SendResult.SENT);

        listener.onChatEvent(event(chatId, authorId, "Привет"));

        ArgumentCaptor<PushMessage> captor = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushSender, org.mockito.Mockito.times(2)).send(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(PushMessage::token)
                .containsExactlyInAnyOrder("token-1", "token-2");
        PushMessage message = captor.getAllValues().getFirst();
        assertThat(message.title()).isEqualTo("Ivan Petrov");
        assertThat(message.body()).isEqualTo("Привет");
        assertThat(message.data()).containsEntry("type", "MESSAGE_CREATED")
                .containsEntry("chatId", chatId.toString())
                .containsEntry("senderId", authorId.toString())
                .containsKey("messageId");
    }

    @Test
    void onlyMessageCreatedTriggersPush() {
        listener.onChatEvent(ChatEventResponse.chatRead(UUID.randomUUID(), UUID.randomUUID()));

        verifyNoInteractions(chatMemberRepository, deviceTokenRepository, pushSender);
    }

    @Test
    void blockedRecipientIsSkippedButOnlineRecipientStillGetsPush() {
        UUID chatId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID blockedId = UUID.randomUUID();
        UUID onlineId = UUID.randomUUID();
        ChatRoom chat = new ChatRoom();
        DeviceToken token = token(UUID.randomUUID(), onlineId, "online-token");

        when(chatMemberRepository.findByChatId(chatId)).thenReturn(List.of(
                member(chat, user(authorId, false)),
                member(chat, user(blockedId, true)),
                member(chat, user(onlineId, false))
        ));
        when(deviceTokenRepository.findByUserIdIn(List.of(onlineId))).thenReturn(List.of(token));
        when(pushSender.send(any())).thenReturn(PushSender.SendResult.SENT);

        listener.onChatEvent(event(chatId, authorId, "Привет"));

        ArgumentCaptor<PushMessage> captor = ArgumentCaptor.forClass(PushMessage.class);
        verify(pushSender).send(captor.capture());
        assertThat(captor.getValue().token()).isEqualTo("online-token");
    }

    @Test
    void invalidTokenIsRemovedFromDatabase() {
        UUID chatId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        ChatRoom chat = new ChatRoom();
        DeviceToken token = token(UUID.randomUUID(), peerId, "stale-token");

        when(chatMemberRepository.findByChatId(chatId)).thenReturn(List.of(
                member(chat, user(authorId, false)),
                member(chat, user(peerId, false))
        ));
        when(deviceTokenRepository.findByUserIdIn(List.of(peerId))).thenReturn(List.of(token));
        when(pushSender.send(any())).thenReturn(PushSender.SendResult.INVALID_TOKEN);

        listener.onChatEvent(event(chatId, authorId, "Привет"));

        verify(deviceTokenRepository).deleteById(token.getId());
    }

    @Test
    void senderFailuresDoNotPropagate() {
        UUID chatId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        ChatRoom chat = new ChatRoom();
        DeviceToken token = token(UUID.randomUUID(), peerId, "token-1");

        when(chatMemberRepository.findByChatId(chatId)).thenReturn(List.of(
                member(chat, user(authorId, false)),
                member(chat, user(peerId, false))
        ));
        when(deviceTokenRepository.findByUserIdIn(List.of(peerId))).thenReturn(List.of(token));
        when(pushSender.send(any())).thenThrow(new RuntimeException("FCM недоступен"));

        assertThatCode(() -> listener.onChatEvent(event(chatId, authorId, "Привет")))
                .doesNotThrowAnyException();
    }

    private ChatEventResponse event(UUID chatId, UUID authorId, String text) {
        UUID messageId = UUID.randomUUID();
        UserSummaryResponse sender = new UserSummaryResponse(
                authorId,
                "author@example.com",
                "Ivan",
                "Petrov",
                null
        );
        MessageResponse message = new MessageResponse(
                messageId,
                chatId,
                sender,
                text,
                List.of(),
                null,
                Instant.now(),
                Instant.now()
        );
        return ChatEventResponse.messageCreated(chatId, message);
    }

    private User user(UUID id, boolean blocked) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        user.setBlocked(blocked);
        return user;
    }

    private ChatMember member(ChatRoom chat, User user) {
        ChatMember member = new ChatMember();
        member.setChat(chat);
        member.setUser(user);
        return member;
    }

    private DeviceToken token(UUID id, UUID userId, String value) {
        DeviceToken token = new DeviceToken();
        ReflectionTestUtils.setField(token, "id", id);
        token.setUser(user(userId, false));
        token.setToken(value);
        token.setPlatform(DevicePlatform.ANDROID);
        return token;
    }
}
