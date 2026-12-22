package sonus.project.security;

import sonus.project.entity.User;
import sonus.project.exception.UnauthorizedException;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.UserRepository;
import sonus.project.service.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompAuthChannelInterceptorTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ChatMemberRepository chatMemberRepository;

    @Mock
    private PresenceService presenceService;

    private StompAuthChannelInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new StompAuthChannelInterceptor(
                jwtService,
                userRepository,
                chatMemberRepository,
                presenceService
        );
    }

    @Test
    void connectWithoutTokenIsRejected() {
        Message<byte[]> message = message(StompCommand.CONNECT, accessor -> {
        });

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("access-токен");
    }

    @Test
    void connectWithInvalidTokenIsRejected() {
        Message<byte[]> message = connectMessage("bad-token");
        when(jwtService.parseAccessToken("bad-token"))
                .thenThrow(new UnauthorizedException("UNAUTHORIZED", "Недействительный токен"));

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void connectWithValidTokenAuthenticatesPrincipal() {
        UUID userId = UUID.randomUUID();
        User user = user(userId);
        user.setAdmin(true);
        Message<byte[]> message = connectMessage("good-token");
        when(jwtService.parseAccessToken("good-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        interceptor.preSend(message, null);

        StompHeaderAccessor accessor = accessor(message);
        assertThat(accessor.getUser()).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        UsernamePasswordAuthenticationToken authentication =
                (UsernamePasswordAuthenticationToken) accessor.getUser();
        assertThat(authentication.getPrincipal()).isInstanceOf(UserPrincipal.class);
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        assertThat(principal.id()).isEqualTo(userId);
        assertThat(principal.admin()).isTrue();
        verify(presenceService).connect("session-1", userId);
    }

    @Test
    void rejectedConnectDoesNotChangePresence() {
        Message<byte[]> message = connectMessage("bad-token");
        when(jwtService.parseAccessToken("bad-token"))
                .thenThrow(new UnauthorizedException("UNAUTHORIZED", "Недействительный токен"));

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class);
        verify(presenceService, never()).connect(anyString(), any());
    }

    @Test
    void disconnectNotifiesPresenceService() {
        Message<byte[]> message = message(StompCommand.DISCONNECT, accessor ->
                accessor.setSessionId("session-1")
        );

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
        verify(presenceService).disconnect("session-1");
    }

    @Test
    void connectWithBlockedUserIsRejected() {
        UUID userId = UUID.randomUUID();
        User user = user(userId);
        user.setBlocked(true);
        Message<byte[]> message = connectMessage("blocked-token");
        when(jwtService.parseAccessToken("blocked-token")).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("заблокирован");
    }

    @Test
    void subscribeToChatWithoutMembershipIsRejected() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/topic/chats/" + chatId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));
        when(chatMemberRepository.existsByChatIdAndUserId(chatId, userId)).thenReturn(false);

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("Нет доступа");
    }

    @Test
    void subscribeToOwnChatIsAllowed() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/topic/chats/" + chatId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));
        when(chatMemberRepository.existsByChatIdAndUserId(chatId, userId)).thenReturn(true);

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    void adminCanSubscribeToAnyChat() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/topic/chats/" + chatId, true);
        User admin = user(userId);
        admin.setAdmin(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(admin));

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(any(), any());
    }

    @Test
    void activityFrameProlongsSessionTtl() {
        UUID userId = UUID.randomUUID();
        UserPrincipal principal = new UserPrincipal(userId, "test@example.com", false, false);
        Message<byte[]> message = message(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setSessionId("session-1");
            accessor.setDestination("/user/queue/events");
            accessor.setUser(new UsernamePasswordAuthenticationToken(
                    principal, null, principal.authorities()
            ));
        });
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));

        interceptor.preSend(message, null);

        verify(presenceService).touch("session-1");
    }

    @Test
    void subscribeToUserQueueIsAllowed() {
        UUID userId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/user/queue/events");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));

        assertThat(interceptor.preSend(message, null)).isSameAs(message);
    }

    @Test
    void subscribeToUnknownDestinationIsRejected() {
        UUID userId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/topic/other");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void subscribeAfterBlockIsRejected() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        Message<byte[]> message = subscribeMessage(userId, "/topic/chats/" + chatId);
        User blocked = user(userId);
        blocked.setBlocked(true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(blocked));

        assertThatThrownBy(() -> interceptor.preSend(message, null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("заблокирован");
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(any(), any());
    }

    private Message<byte[]> connectMessage(String token) {
        return message(
                StompCommand.CONNECT,
                accessor -> {
                    accessor.setSessionId("session-1");
                    accessor.addNativeHeader("Authorization", "Bearer " + token);
                }
        );
    }

    private Message<byte[]> subscribeMessage(UUID userId, String destination) {
        return subscribeMessage(userId, destination, false);
    }

    private Message<byte[]> subscribeMessage(UUID userId, String destination, boolean admin) {
        UserPrincipal principal = new UserPrincipal(userId, "test@example.com", admin, false);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.authorities()
                );
        return message(StompCommand.SUBSCRIBE, accessor -> {
            accessor.setDestination(destination);
            accessor.setUser(authentication);
        });
    }

    private Message<byte[]> message(
            StompCommand command,
            Consumer<StompHeaderAccessor> customizer
    ) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setLeaveMutable(true);
        customizer.accept(accessor);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private StompHeaderAccessor accessor(Message<byte[]> message) {
        return MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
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
