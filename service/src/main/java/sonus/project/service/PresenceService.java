package sonus.project.service;

import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import sonus.project.dto.chat.UserPresenceResponse;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class PresenceService {

    private static final Duration TYPING_THROTTLE = Duration.ofMillis(700);

    private final ChatMemberRepository chatMemberRepository;
    private final ChatEventPublisher eventPublisher;
    private final PresenceState state;
    private final long typingTtlMs;

        private final Map<TypingKey, TypingSignal> lastTypingSignal = new ConcurrentHashMap<>();

    public PresenceService(
            ChatMemberRepository chatMemberRepository,
            ChatEventPublisher eventPublisher,
            long typingTtlMs
    ) {
        this(chatMemberRepository, eventPublisher, new LocalPresenceState(), typingTtlMs);
    }

    @Autowired
    public PresenceService(
            ChatMemberRepository chatMemberRepository,
            ChatEventPublisher eventPublisher,
            PresenceState state,
            @Value("${app.presence.typing-ttl-ms:30000}") long typingTtlMs
    ) {
        this.chatMemberRepository = chatMemberRepository;
        this.eventPublisher = eventPublisher;
        this.state = state;
        this.typingTtlMs = typingTtlMs;
    }

    public void connect(String sessionId, UUID userId) {
        if (sessionId == null || userId == null) {
            return;
        }
        if (state.connect(sessionId, userId)) {
            publishPresence(userId, true, Instant.now());
        }
    }

    public void touch(String sessionId) {
        if (sessionId != null) {
            state.touch(sessionId, Instant.now());
        }
    }

    @Scheduled(
            initialDelayString = "${app.presence.session-reaper-ms:60000}",
            fixedDelayString = "${app.presence.session-reaper-ms:60000}"
    )
    public void reapSessions() {
        for (UUID userId : state.reapSessions()) {
            markOffline(userId);
        }
    }

    public void disconnect(String sessionId) {
        if (sessionId == null) {
            return;
        }
        state.disconnect(sessionId).ifPresent(this::markOffline);
    }

    public UserPresenceResponse snapshot(UUID userId) {
        return new UserPresenceResponse(
                userId,
                state.isOnline(userId),
                state.lastSeen(userId)
        );
    }

    public void setTyping(UUID userId, UUID chatId, boolean typing) {
        TypingKey key = new TypingKey(chatId, userId);
        Instant at = Instant.now();
        state.setTyping(chatId, userId, typing, at);
        publishTyping(key, typing, at, false);
    }

    @Scheduled(
            initialDelayString = "${app.presence.typing-ttl-ms:30000}",
            fixedDelayString = "${app.presence.typing-ttl-ms:30000}"
    )
    public void expireTyping() {
        Instant now = Instant.now();
        state.activeTyping().forEach((key, startedAt) -> {
            if (now.isAfter(startedAt.plusMillis(typingTtlMs))) {
                state.removeTyping(key);
                lastTypingSignal.remove(key);
                publishTyping(key, false, now, true);
            }
        });
                        lastTypingSignal.entrySet().removeIf(entry ->
                now.isAfter(entry.getValue().at().plusMillis(typingTtlMs))
        );
    }

    @EventListener
    public void onSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        UUID userId = extractUserId(accessor.getUser());
        if (userId != null) {
            connect(accessor.getSessionId(), userId);
        }
    }

    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        disconnect(event.getSessionId());
    }

    public void markOffline(UUID userId) {
        markOffline(userId, chatMemberRepository.findChatIdsByUserId(userId));
    }

    public void removedFromChat(UUID userId, UUID chatId) {
        Instant at = Instant.now();
        TypingKey key = new TypingKey(chatId, userId);
        state.removeTyping(key);
        lastTypingSignal.remove(key);
        eventPublisher.publish(UserPresenceEventResponse.offline(chatId, userId, at));
        publishTyping(key, false, at, true);
    }

    public void markOffline(UUID userId, Collection<UUID> chatIds) {
        Instant at = Instant.now();
        state.markOffline(userId, at);
        Set<UUID> targets = chatIds == null ? Set.of() : Set.copyOf(chatIds);

        List<TypingKey> keys = state.activeTyping().keySet().stream()
                .filter(key -> key.userId().equals(userId))
                .filter(key -> targets.isEmpty() || targets.contains(key.chatId()))
                .toList();
        keys.forEach(state::removeTyping);
        keys.forEach(lastTypingSignal::remove);

        for (UUID chatId : targets) {
            eventPublisher.publish(UserPresenceEventResponse.offline(chatId, userId, at));
        }
        keys.forEach(key -> publishTyping(key, false, at, true));
    }

    private void publishPresence(UUID userId, boolean online, Instant at) {
        for (UUID chatId : chatMemberRepository.findChatIdsByUserId(userId)) {
            eventPublisher.publish(online
                    ? UserPresenceEventResponse.online(chatId, userId, at)
                    : UserPresenceEventResponse.offline(chatId, userId, at));
        }
    }

    private void publishTyping(TypingKey key, boolean typing, Instant at, boolean force) {
        TypingSignal previous = lastTypingSignal.get(key);
        if (!force && previous != null
                && previous.typing() == typing
                && at.isBefore(previous.at().plus(TYPING_THROTTLE))) {
            return;
        }
        lastTypingSignal.put(key, new TypingSignal(typing, at));
        eventPublisher.publish(typing
                ? ChatTypingEventResponse.started(key.chatId(), key.userId(), at)
                : ChatTypingEventResponse.stopped(key.chatId(), key.userId(), at));
    }

    private UUID extractUserId(Principal principal) {
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof UserPrincipal userPrincipal) {
            return userPrincipal.id();
        }
        return null;
    }

    private record TypingSignal(boolean typing, Instant at) {
    }
}
