package sonus.project.security;

import sonus.project.entity.User;
import sonus.project.exception.UnauthorizedException;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.UserRepository;
import sonus.project.service.PresenceService;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String TOKEN_HEADER = "token";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String USER_DESTINATION_PREFIX = "/user/";
    private static final String CHAT_TOPIC_PREFIX = "/topic/chats/";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final PresenceService presenceService;

    public StompAuthChannelInterceptor(
            JwtService jwtService,
            UserRepository userRepository,
            ChatMemberRepository chatMemberRepository,
            PresenceService presenceService
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.chatMemberRepository = chatMemberRepository;
        this.presenceService = presenceService;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                message,
                StompHeaderAccessor.class
        );
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
                        if (accessor.getCommand() != StompCommand.CONNECT
                && accessor.getCommand() != StompCommand.DISCONNECT
                && accessor.getSessionId() != null) {
            presenceService.touch(accessor.getSessionId());
        }

        return switch (accessor.getCommand()) {
            case CONNECT -> authenticate(message, accessor);
            case SUBSCRIBE -> authorizeSubscription(message, accessor);
            case DISCONNECT -> {
                presenceService.disconnect(accessor.getSessionId());
                yield message;
            }
            default -> message;
        };
    }

    private Message<?> authenticate(Message<?> message, StompHeaderAccessor accessor) {
        String token = extractToken(accessor);
        if (token == null) {
            throw new MessagingException("Требуется access-токен");
        }

        UUID userId;
        try {
            userId = jwtService.parseAccessToken(token);
        } catch (UnauthorizedException exception) {
            throw new MessagingException("Недействительный access-токен", exception);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new MessagingException("Пользователь не найден"));
        if (user.isBlocked()) {
            throw new MessagingException("Пользователь заблокирован");
        }

        UserPrincipal principal = new UserPrincipal(
                user.getId(),
                user.getEmail(),
                user.isAdmin(),
                user.isManager()
        );
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.authorities()
                );
        accessor.setUser(authentication);
        presenceService.connect(accessor.getSessionId(), principal.id());
        return message;
    }

    private Message<?> authorizeSubscription(Message<?> message, StompHeaderAccessor accessor) {
        UserPrincipal principal = requirePrincipal(accessor);
        String destination = accessor.getDestination();
        if (destination == null) {
            throw new MessagingException("Не указан destination подписки");
        }

                        User current = userRepository.findById(principal.id())
                .orElseThrow(() -> new MessagingException("Пользователь не найден"));
        if (current.isBlocked()) {
            throw new MessagingException("Пользователь заблокирован");
        }

        if (destination.startsWith(USER_DESTINATION_PREFIX)) {
            return message;
        }

        UUID chatId = parseChatTopic(destination);
        if (chatId == null) {
            throw new MessagingException("Подписка на этот канал запрещена");
        }
        if (!current.isAdmin()
                && !chatMemberRepository.existsByChatIdAndUserId(chatId, principal.id())) {
            throw new MessagingException("Нет доступа к чату " + chatId);
        }
        return message;
    }

    private UserPrincipal requirePrincipal(StompHeaderAccessor accessor) {
        if (accessor.getUser() instanceof UsernamePasswordAuthenticationToken authentication
                && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        throw new MessagingException("Требуется аутентификация");
    }

    private String extractToken(StompHeaderAccessor accessor) {
        String authorization = accessor.getFirstNativeHeader(AUTHORIZATION_HEADER);
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        String token = accessor.getFirstNativeHeader(TOKEN_HEADER);
        return token == null || token.isBlank() ? null : token.trim();
    }

    private UUID parseChatTopic(String destination) {
        if (!destination.startsWith(CHAT_TOPIC_PREFIX)) {
            return null;
        }
        String rest = destination.substring(CHAT_TOPIC_PREFIX.length());
        int slash = rest.indexOf('/');
        String id = slash < 0 ? rest : rest.substring(0, slash);
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
