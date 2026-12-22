package sonus.project.security;

import sonus.project.entity.User;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.UserRepository;
import sonus.project.service.PresenceState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompOutboundAuthorizationInterceptorTest {

    private static final String SESSION_ID = "session-1";

    @Mock
    private PresenceState presenceState;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatMemberRepository chatMemberRepository;

    private StompOutboundAuthorizationInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new StompOutboundAuthorizationInterceptor(
                presenceState,
                userRepository,
                chatMemberRepository
        );
    }

    @Test
    void deliversChatEventToCurrentMember() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        mockSessionUser(userId, user(userId));
        when(chatMemberRepository.existsByChatIdAndUserId(chatId, userId)).thenReturn(true);

        assertThat(interceptor.preSend(message("/topic/chats/" + chatId), null)).isNotNull();
    }

    @Test
    void dropsChatEventAfterUserWasKicked() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        mockSessionUser(userId, user(userId));

        assertThat(interceptor.preSend(message("/topic/chats/" + chatId), null)).isNull();
    }

    @Test
    void dropsEventsForBlockedUser() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        User blocked = user(userId);
        blocked.setBlocked(true);
        mockSessionUser(userId, blocked);

        assertThat(interceptor.preSend(message("/topic/chats/" + chatId), null)).isNull();
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(any(), any());
    }

    @Test
    void adminWithoutMembershipStillReceivesEvents() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        User admin = user(userId);
        admin.setAdmin(true);
        mockSessionUser(userId, admin);

        assertThat(interceptor.preSend(message("/topic/chats/" + chatId), null)).isNotNull();
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(any(), any());
    }

    @Test
    void dropsEventsForDeletedUser() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        mockSessionUser(userId, null);

        assertThat(interceptor.preSend(message("/topic/chats/" + chatId), null)).isNull();
    }

    @Test
    void deliversPersonalQueueEventToActiveUser() {
        UUID userId = UUID.randomUUID();
        mockSessionUser(userId, user(userId));

        assertThat(interceptor.preSend(message("/user/queue/events"), null)).isNotNull();
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(any(), any());
    }

    @Test
    void passesMessagesWithoutKnownSession() {
        when(presenceState.userIdForSession(SESSION_ID)).thenReturn(Optional.empty());

        assertThat(interceptor.preSend(message("/topic/chats/" + UUID.randomUUID()), null))
                .isNotNull();
    }

    private void mockSessionUser(UUID userId, User user) {
        when(presenceState.userIdForSession(SESSION_ID)).thenReturn(Optional.of(userId));
        when(userRepository.findById(userId)).thenReturn(Optional.ofNullable(user));
    }

    private Message<byte[]> message(String destination) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        accessor.setSessionId(SESSION_ID);
        accessor.setDestination(destination);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private User user(UUID id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("test@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        return user;
    }
}
