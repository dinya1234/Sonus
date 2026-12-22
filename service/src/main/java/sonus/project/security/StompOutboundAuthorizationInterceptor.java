package sonus.project.security;

import sonus.project.entity.User;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.UserRepository;
import sonus.project.service.PresenceState;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class StompOutboundAuthorizationInterceptor implements ChannelInterceptor {

    private static final String CHAT_TOPIC_PREFIX = "/topic/chats/";

    private final PresenceState presenceState;
    private final UserRepository userRepository;
    private final ChatMemberRepository chatMemberRepository;

    public StompOutboundAuthorizationInterceptor(
            PresenceState presenceState,
            UserRepository userRepository,
            ChatMemberRepository chatMemberRepository
    ) {
        this.presenceState = presenceState;
        this.userRepository = userRepository;
        this.chatMemberRepository = chatMemberRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.wrap(message);
        if (accessor.getMessageType() != SimpMessageType.MESSAGE) {
            return message;
        }
        String sessionId = accessor.getSessionId();
        if (sessionId == null) {
                        return message;
        }
        UUID userId = presenceState.userIdForSession(sessionId).orElse(null);
        if (userId == null) {
            return message;
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.isBlocked()) {
            return null;
        }

        UUID chatId = parseChatTopic(accessor.getDestination());
        if (chatId != null
                && !user.isAdmin()
                && !chatMemberRepository.existsByChatIdAndUserId(chatId, userId)) {
            return null;
        }
        return message;
    }

    private UUID parseChatTopic(String destination) {
        if (destination == null || !destination.startsWith(CHAT_TOPIC_PREFIX)) {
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
