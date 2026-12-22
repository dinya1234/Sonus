package sonus.project.service;

import sonus.project.dto.chat.ChatEventType;
import sonus.project.dto.chat.ChatTypingEventResponse;
import sonus.project.dto.chat.UserPresenceEventResponse;
import sonus.project.dto.chat.UserPresenceResponse;
import sonus.project.repository.ChatMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceServiceTest {

    @Mock
    private ChatMemberRepository chatMemberRepository;

    @Mock
    private ChatEventPublisher eventPublisher;

    @Mock
    private PresenceState state;

    private PresenceService service;

    @BeforeEach
    void setUp() {
        service = new PresenceService(chatMemberRepository, eventPublisher, 30_000L);
    }

    @Test
    void firstSessionPublishesOnlineOnlyOnce() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        when(chatMemberRepository.findChatIdsByUserId(userId)).thenReturn(List.of(chatId));

        service.connect("session-1", userId);
        service.connect("session-2", userId);

        ArgumentCaptor<UserPresenceEventResponse> events =
                ArgumentCaptor.forClass(UserPresenceEventResponse.class);
        verify(eventPublisher).publish(events.capture());
        assertThat(events.getValue().type()).isEqualTo(ChatEventType.USER_ONLINE);
        assertThat(events.getValue().chatId()).isEqualTo(chatId);
        assertThat(events.getValue().userId()).isEqualTo(userId);
        assertThat(events.getValue().online()).isTrue();
    }

    @Test
    void lastDisconnectPublishesOfflineAndStopsTyping() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        when(chatMemberRepository.findChatIdsByUserId(userId)).thenReturn(List.of(chatId));

        service.connect("session-1", userId);
        service.setTyping(userId, chatId, true);
        clearInvocations(eventPublisher);

        service.disconnect("session-1");

        ArgumentCaptor<UserPresenceEventResponse> presence =
                ArgumentCaptor.forClass(UserPresenceEventResponse.class);
        verify(eventPublisher).publish(presence.capture());
        assertThat(presence.getValue().type()).isEqualTo(ChatEventType.USER_OFFLINE);
        assertThat(presence.getValue().online()).isFalse();

        ArgumentCaptor<ChatTypingEventResponse> typing =
                ArgumentCaptor.forClass(ChatTypingEventResponse.class);
        verify(eventPublisher).publish(typing.capture());
        assertThat(typing.getValue().type()).isEqualTo(ChatEventType.TYPING_STOPPED);
        assertThat(typing.getValue().chatId()).isEqualTo(chatId);
        assertThat(typing.getValue().userId()).isEqualTo(userId);
    }

    @Test
    void repeatedDisconnectDoesNotRepublishOffline() {
        when(chatMemberRepository.findChatIdsByUserId(any())).thenReturn(List.of());

        service.connect("session-1", UUID.randomUUID());
        clearInvocations(eventPublisher);

        service.disconnect("session-1");
        service.disconnect("session-1");

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void snapshotReflectsSessionsAndLastSeen() {
        UUID userId = UUID.randomUUID();
        when(chatMemberRepository.findChatIdsByUserId(userId)).thenReturn(List.of());

        assertThat(service.snapshot(userId).online()).isFalse();
        service.connect("session-1", userId);
        UserPresenceResponse online = service.snapshot(userId);
        assertThat(online.userId()).isEqualTo(userId);
        assertThat(online.online()).isTrue();

        service.disconnect("session-1");
        UserPresenceResponse offline = service.snapshot(userId);
        assertThat(offline.online()).isFalse();
        assertThat(offline.lastSeen()).isNotNull();
    }

    @Test
    void typingEventsAreThrottledByState() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        service.setTyping(userId, chatId, true);
        service.setTyping(userId, chatId, true);
        service.setTyping(userId, chatId, false);

        ArgumentCaptor<ChatTypingEventResponse> events =
                ArgumentCaptor.forClass(ChatTypingEventResponse.class);
        verify(eventPublisher, times(2)).publish(events.capture());
        assertThat(events.getAllValues().get(0).type()).isEqualTo(ChatEventType.TYPING_STARTED);
        assertThat(events.getAllValues().get(1).type()).isEqualTo(ChatEventType.TYPING_STOPPED);
    }

    @Test
    void offlineIsPublishedForGivenChatsEvenAfterMembershipRemoval() {
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        service.markOffline(userId, List.of(chatId));

        ArgumentCaptor<UserPresenceEventResponse> events =
                ArgumentCaptor.forClass(UserPresenceEventResponse.class);
        verify(eventPublisher).publish(events.capture());
        assertThat(events.getValue().type()).isEqualTo(ChatEventType.USER_OFFLINE);
        assertThat(events.getValue().chatId()).isEqualTo(chatId);
    }

    @Test
    void typingSignalsArePrunedWithExpiredTyping() {
        PresenceService shortLived = new PresenceService(chatMemberRepository, eventPublisher, -1L);
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        shortLived.setTyping(userId, chatId, true);
        shortLived.expireTyping();

        @SuppressWarnings("unchecked")
        Map<Object, Object> signals = (Map<Object, Object>)
                ReflectionTestUtils.getField(shortLived, "lastTypingSignal");
        assertThat(signals).isEmpty();
    }

    @Test
    void touchProlongsSessionTtl() {
        PresenceService redisBacked =
                new PresenceService(chatMemberRepository, eventPublisher, state, 30_000L);

        redisBacked.touch("session-1");

        verify(state).touch(org.mockito.ArgumentMatchers.eq("session-1"), any(Instant.class));
    }

    @Test
    void reaperPublishesOfflineForOrphanedUsers() {
        PresenceService redisBacked =
                new PresenceService(chatMemberRepository, eventPublisher, state, 30_000L);
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        when(state.reapSessions()).thenReturn(List.of(userId));
        when(chatMemberRepository.findChatIdsByUserId(userId)).thenReturn(List.of(chatId));

        redisBacked.reapSessions();

        ArgumentCaptor<UserPresenceEventResponse> events =
                ArgumentCaptor.forClass(UserPresenceEventResponse.class);
        verify(eventPublisher).publish(events.capture());
        assertThat(events.getValue().type()).isEqualTo(ChatEventType.USER_OFFLINE);
        assertThat(events.getValue().userId()).isEqualTo(userId);
        assertThat(events.getValue().chatId()).isEqualTo(chatId);
    }

    @Test
    void expiredTypingIsStoppedAutomatically() {
        PresenceService shortLived = new PresenceService(chatMemberRepository, eventPublisher, -1L);
        UUID userId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        shortLived.setTyping(userId, chatId, true);
        shortLived.expireTyping();

        ArgumentCaptor<ChatTypingEventResponse> events =
                ArgumentCaptor.forClass(ChatTypingEventResponse.class);
        verify(eventPublisher, times(2)).publish(events.capture());
        assertThat(events.getAllValues().get(1).type()).isEqualTo(ChatEventType.TYPING_STOPPED);
    }
}
