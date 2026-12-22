package sonus.project.service;

import sonus.project.dto.chat.ChatEventResponse;
import sonus.project.dto.chat.ChatResponse;
import sonus.project.dto.chat.CreateChatRequest;
import sonus.project.dto.chat.MessagePageResponse;
import sonus.project.dto.chat.SendMessageRequest;
import sonus.project.dto.chat.TypingRequest;
import sonus.project.dto.chat.UpdateChatRequest;
import sonus.project.dto.chat.UpdateMessageRequest;
import sonus.project.dto.chat.UserPresenceResponse;
import sonus.project.dto.common.PageResponse;
import sonus.project.entity.ChatMember;
import sonus.project.entity.ChatRoom;
import sonus.project.entity.ChatType;
import sonus.project.entity.Message;
import sonus.project.entity.MessageAttachment;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ChatMemberRepository;
import sonus.project.repository.ChatRoomRepository;
import sonus.project.repository.MessageAttachmentRepository;
import sonus.project.repository.MessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ChatMemberRepository chatMemberRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private MessageAttachmentRepository attachmentRepository;

    @Mock
    private FileStorage fileStorage;

    @Mock
    private ConcertAccessService accessService;

    @Mock
    private ChatAccessService chatAccessService;

    @Mock
    private ChatEventPublisher eventPublisher;

    @Mock
    private PresenceService presenceService;

    private ChatService service;

    @BeforeEach
    void setUp() {
        service = new ChatService(
                chatRoomRepository,
                chatMemberRepository,
                messageRepository,
                attachmentRepository,
                fileStorage,
                accessService,
                chatAccessService,
                eventPublisher,
                presenceService
        );
    }

    @Test
    void privateChatIsIdempotentByDirectKey() {
        UUID actorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User actor = user();
        User peer = user();
        ChatRoom existing = chat(ChatType.PRIVATE, actor);

        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(accessService.requireUser(peerId)).thenReturn(peer);
        when(chatRoomRepository.findByDirectKey(anyString())).thenReturn(Optional.of(existing));
        when(chatMemberRepository.findByChatId(existing.getId())).thenReturn(List.of(
                member(existing, actor),
                member(existing, peer)
        ));

        ChatResponse response = service.create(actorId, new CreateChatRequest(
                ChatType.PRIVATE,
                null,
                null,
                null,
                peerId,
                null
        ));

        assertThat(response.id()).isEqualTo(existing.getId());
        assertThat(response.type()).isEqualTo(ChatType.PRIVATE);
        verify(chatRoomRepository, never()).save(any());
    }

    @Test
    void privateChatWithSelfIsRejected() {
        UUID actorId = UUID.randomUUID();

        when(accessService.requireActiveUser(actorId)).thenReturn(user());

        assertThatThrownBy(() -> service.create(actorId, new CreateChatRequest(
                ChatType.PRIVATE,
                null,
                null,
                null,
                actorId,
                null
        )))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verify(accessService, never()).requireUser(any());
    }

    @Test
    void blockedPeerIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User blocked = user();
        blocked.setBlocked(true);

        when(accessService.requireActiveUser(actorId)).thenReturn(user());
        when(accessService.requireUser(peerId)).thenReturn(blocked);

        assertThatThrownBy(() -> service.create(actorId, new CreateChatRequest(
                ChatType.PRIVATE,
                null,
                null,
                null,
                peerId,
                null
        )))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));
    }

    @Test
    void privateChatAddsBothParticipants() {
        UUID actorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User actor = user();
        User peer = user();
        ReflectionTestUtils.setField(actor, "id", actorId);
        ReflectionTestUtils.setField(peer, "id", peerId);

        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(accessService.requireUser(peerId)).thenReturn(peer);
        when(chatRoomRepository.findByDirectKey(anyString())).thenReturn(Optional.empty());
        when(chatRoomRepository.insertPrivateChatIfAbsent(
                any(UUID.class),
                eq(actorId),
                anyString(),
                any()
        )).thenReturn(1);
        when(chatRoomRepository.findById(any(UUID.class))).thenAnswer(invocation -> {
            ChatRoom created = chat(ChatType.PRIVATE, actor);
            ReflectionTestUtils.setField(created, "id", invocation.getArgument(0));
            return Optional.of(created);
        });

        ChatResponse response = service.create(actorId, new CreateChatRequest(
                ChatType.PRIVATE,
                null,
                null,
                null,
                peerId,
                null
        ));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMember>> membersCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatMemberRepository).saveAll(membersCaptor.capture());
        assertThat(membersCaptor.getValue()).hasSize(2);
        assertThat(response.members()).hasSize(2);
    }

    @Test
    void privateChatReturnsConcurrentlyCreatedChatInsteadOfFailing() {
        UUID actorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User actor = user();
        User peer = user();
        ChatRoom concurrent = chat(ChatType.PRIVATE, actor);

        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(accessService.requireUser(peerId)).thenReturn(peer);
        when(chatRoomRepository.findByDirectKey(anyString()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(concurrent));
        when(chatRoomRepository.insertPrivateChatIfAbsent(
                any(UUID.class),
                eq(actorId),
                anyString(),
                any()
        )).thenReturn(0);
        when(chatMemberRepository.findByChatId(concurrent.getId()))
                .thenReturn(List.of(member(concurrent, actor), member(concurrent, peer)));

        ChatResponse response = service.create(actorId, new CreateChatRequest(
                ChatType.PRIVATE,
                null,
                null,
                null,
                peerId,
                null
        ));

        assertThat(response.id()).isEqualTo(concurrent.getId());
        assertThat(response.members()).hasSize(2);
        verify(chatRoomRepository, never()).findById(any(UUID.class));
        verify(chatMemberRepository, never()).saveAll(anyList());
    }

    @Test
    void groupWithoutConcertRequiresPlatformManager() {
        UUID actorId = UUID.randomUUID();

        when(accessService.requirePlatformManagerOrAdmin(actorId))
                .thenThrow(new ForbiddenException("MANAGER_REQUIRED", "Недостаточно прав"));

        assertThatThrownBy(() -> service.create(actorId, new CreateChatRequest(
                ChatType.GROUP,
                "Group",
                null,
                null,
                null,
                null
        )))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("MANAGER_REQUIRED"));

        verify(chatRoomRepository, never()).save(any());
    }

    @Test
    void concertGroupRequiresConcertManager() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();

        doThrow(new ForbiddenException("ACCESS_DENIED", "Недостаточно прав"))
                .when(accessService)
                .requireManagerOfConcert(actorId, concertId);

        assertThatThrownBy(() -> service.create(actorId, new CreateChatRequest(
                ChatType.GROUP,
                "Group",
                null,
                concertId,
                null,
                null
        )))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));

        verify(chatRoomRepository, never()).save(any());
    }

    @Test
    void managerCreatesGroupWithParticipants() {
        UUID actorId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        User manager = user();
        User peer = user();
        ReflectionTestUtils.setField(manager, "id", actorId);
        ReflectionTestUtils.setField(peer, "id", peerId);

        when(accessService.requirePlatformManagerOrAdmin(actorId)).thenReturn(manager);
        when(accessService.requireUser(peerId)).thenReturn(peer);

        ChatResponse response = service.create(actorId, new CreateChatRequest(
                ChatType.GROUP,
                " Group ",
                " Description ",
                null,
                null,
                List.of(peerId, actorId)
        ));

        ArgumentCaptor<ChatRoom> chatCaptor = ArgumentCaptor.forClass(ChatRoom.class);
        verify(chatRoomRepository).save(chatCaptor.capture());
        assertThat(chatCaptor.getValue().getTitle()).isEqualTo("Group");
        assertThat(chatCaptor.getValue().getDescription()).isEqualTo("Description");
        assertThat(chatCaptor.getValue().getType()).isEqualTo(ChatType.GROUP);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMember>> membersCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatMemberRepository).saveAll(membersCaptor.capture());
        assertThat(membersCaptor.getValue()).hasSize(2);
        assertThat(response.members()).hasSize(2);
    }

    @Test
    void negativeMessagePageIsRejectedBeforeQuery() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user());
        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(user(), chat));

        assertThatThrownBy(() -> service.listMessages(actorId, chat.getId(), -1, 50))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verifyNoInteractions(messageRepository);
    }

    @Test
    void messagePageSizeIsCappedAtHundred() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user());
        Page<Message> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 100), 0);

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(user(), chat));
        when(messageRepository.findByChatIdOrderByCreatedAtDescIdDesc(
                eq(chat.getId()),
                any(Pageable.class)
        )).thenReturn(emptyPage);

        MessagePageResponse response = service.listMessages(actorId, chat.getId(), 0, 500);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(messageRepository).findByChatIdOrderByCreatedAtDescIdDesc(
                eq(chat.getId()),
                pageableCaptor.capture()
        );
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(response.size()).isEqualTo(100);
    }

    @Test
    void blankMessageIsRejected() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));

        assertThatThrownBy(() -> service.sendMessage(
                actorId,
                chat.getId(),
                new SendMessageRequest("   ")
        ))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verify(messageRepository, never()).save(any());
    }

    @Test
    void sendMessagePersistsMessageAndMarksChatActive() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));

        service.sendMessage(actorId, chat.getId(), new SendMessageRequest("  Hello  "));

        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).save(messageCaptor.capture());
        Message message = messageCaptor.getValue();
        assertThat(message.getText()).isEqualTo("Hello");
        assertThat(message.getSender()).isSameAs(actor);
        assertThat(message.getChat()).isSameAs(chat);
        assertThat(chat.getUpdatedAt()).isNotNull();
        verify(chatRoomRepository).findForUpdate(chat.getId());
    }

    @Test
    void updateReplacesMembers() {
        UUID actorId = UUID.randomUUID();
        UUID oldPeerId = UUID.randomUUID();
        UUID newPeerId = UUID.randomUUID();
        User actor = user();
        User oldPeer = user();
        User newPeer = user();
        ReflectionTestUtils.setField(oldPeer, "id", oldPeerId);
        ReflectionTestUtils.setField(newPeer, "id", newPeerId);
        ChatRoom chat = chat(ChatType.GROUP, actor);
        ChatMember actorMember = member(chat, actor);
        ChatMember oldMember = member(chat, oldPeer);
        ChatMember newMember = member(chat, newPeer);

        when(chatAccessService.requireGroupManager(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(accessService.requireUser(newPeerId)).thenReturn(newPeer);
        when(chatMemberRepository.findByChatId(chat.getId()))
                .thenReturn(List.of(actorMember, oldMember));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(actorMember, newMember));

        ChatResponse response = service.update(
                actorId,
                chat.getId(),
                new UpdateChatRequest(" New title ", null, List.of(newPeerId))
        );

        assertThat(chat.getTitle()).isEqualTo("New title");
        assertThat(response.members()).hasSize(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMember>> removedCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatMemberRepository).deleteAll(removedCaptor.capture());
        assertThat(removedCaptor.getValue()).extracting(member -> member.getUser().getId())
                .containsExactly(oldPeerId);
        verify(presenceService).removedFromChat(oldPeerId, chat.getId());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMember>> addedCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatMemberRepository).saveAll(addedCaptor.capture());
        assertThat(addedCaptor.getValue()).extracting(member -> member.getUser().getId())
                .containsExactly(newPeerId);
    }

    @Test
    void updateWithoutTitleKeepsTitleAndChangesDescription() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        chat.setDescription("Old description");

        when(chatAccessService.requireGroupManager(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(member(chat, actor)));

        ChatResponse response = service.update(
                actorId,
                chat.getId(),
                new UpdateChatRequest(null, " New description ", null)
        );

        assertThat(chat.getTitle()).isEqualTo("Chat");
        assertThat(chat.getDescription()).isEqualTo("New description");
        assertThat(response.description()).isEqualTo("New description");
        verify(chatMemberRepository, never()).deleteAll(anyList());
        verify(chatMemberRepository, never()).saveAll(anyList());
    }

    @Test
    void adminEditingForeignGroupIsNotAddedAsMember() {
        UUID actorId = UUID.randomUUID();
        UUID oldPeerId = UUID.randomUUID();
        UUID newPeerId = UUID.randomUUID();
        User admin = user();
        admin.setAdmin(true);
        ReflectionTestUtils.setField(admin, "id", actorId);
        User creator = user();
        User oldPeer = user();
        User newPeer = user();
        ReflectionTestUtils.setField(oldPeer, "id", oldPeerId);
        ReflectionTestUtils.setField(newPeer, "id", newPeerId);
        ChatRoom chat = chat(ChatType.GROUP, creator);
        ChatMember creatorMember = member(chat, creator);
        ChatMember oldMember = member(chat, oldPeer);
        ChatMember newMember = member(chat, newPeer);

        when(chatAccessService.requireGroupManager(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(admin, chat));
        when(chatMemberRepository.existsByChatIdAndUserId(chat.getId(), actorId)).thenReturn(false);
        when(accessService.requireUser(newPeerId)).thenReturn(newPeer);
        when(chatMemberRepository.findByChatId(chat.getId()))
                .thenReturn(List.of(creatorMember, oldMember));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(creatorMember, newMember));

        service.update(actorId, chat.getId(), new UpdateChatRequest(null, null, List.of(newPeerId)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ChatMember>> addedCaptor = ArgumentCaptor.forClass(List.class);
        verify(chatMemberRepository).saveAll(addedCaptor.capture());
        assertThat(addedCaptor.getValue())
                .extracting(member -> member.getUser().getId())
                .containsExactly(newPeerId)
                .doesNotContain(actorId);
    }

    @Test
    void deleteUsesAccessCheck() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user());
        when(chatAccessService.requireDeletable(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(user(), chat));

        service.delete(actorId, chat.getId());

        verify(chatRoomRepository).findForUpdate(chat.getId());
        verify(chatRoomRepository).delete(chat);
    }

    @Test
    void deleteRemovesStoredAttachmentFiles() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        Message message = message(chat, actor);
        MessageAttachment first = attachment(message, "chat-attachments/chat/a.txt");
        MessageAttachment second = attachment(message, "chat-attachments/chat/b.txt");

        when(chatAccessService.requireDeletable(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(attachmentRepository.findByMessageChatId(chat.getId()))
                .thenReturn(List.of(first, second));

        service.delete(actorId, chat.getId());

        verify(chatRoomRepository).delete(chat);
        verify(fileStorage).delete("chat-attachments/chat/a.txt");
        verify(fileStorage).delete("chat-attachments/chat/b.txt");
    }

    @Test
    void updateReturnsLastMessageAndUnreadCount() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        Message last = message(chat, actor);
        last.setText("Last message");
        MessageRepository.UnreadCount unread = unreadCount(chat.getId(), 4);

        when(chatAccessService.requireGroupManager(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(member(chat, actor)));
        when(messageRepository.findLastMessageIds(anyList()))
                .thenReturn(List.of(last.getId()));
        when(messageRepository.findAllByIdIn(anyList())).thenReturn(List.of(last));
        when(attachmentRepository.findByMessageIdInOrderByCreatedAtAscIdAsc(anyList()))
                .thenReturn(List.of());
        when(messageRepository.countUnreadByChatIds(anyList(), eq(actorId)))
                .thenReturn(List.of(unread));

        ChatResponse response = service.update(
                actorId,
                chat.getId(),
                new UpdateChatRequest(null, null, null)
        );

        assertThat(response.lastMessage()).isNotNull();
        assertThat(response.lastMessage().text()).isEqualTo("Last message");
        assertThat(response.unreadCount()).isEqualTo(4);
    }

    @Test
    void listMineReturnsChatsWithMembers() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        User peer = user();
        ChatRoom chat = chat(ChatType.PRIVATE, actor);

        PageRequest pageable = PageRequest.of(0, 50);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(chatRoomRepository.findAllByMemberId(actorId, pageable))
                .thenReturn(new PageImpl<>(List.of(chat), pageable, 1));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(member(chat, actor), member(chat, peer)));

        PageResponse<ChatResponse> response = service.listMine(actorId, 0, 50);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().members()).hasSize(2);
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    void adminListsAllChats() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        PageRequest pageable = PageRequest.of(0, 50);

        when(chatRoomRepository.findAllForListing(pageable))
                .thenReturn(new PageImpl<>(List.of(chat), pageable, 1));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(member(chat, actor)));

        PageResponse<ChatResponse> response = service.listAll(actorId, 0, 50);

        assertThat(response.items()).hasSize(1);
        verify(accessService).requireAdmin(actorId);
    }

    @Test
    void chatListsValidatePagingAndLimitPageSize() {
        UUID actorId = UUID.randomUUID();
        PageRequest clamped = PageRequest.of(2, 100);

        assertThatThrownBy(() -> service.listMine(actorId, -1, 50))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        assertThatThrownBy(() -> service.listAll(actorId, 0, 0))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        when(chatRoomRepository.findAllByMemberId(actorId, clamped))
                .thenReturn(new PageImpl<>(List.of(), clamped, 0));
        assertThat(service.listMine(actorId, 2, 500).items()).isEmpty();
    }

    @Test
    void searchMineNormalizesQueryAndEscapesWildcards() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        PageRequest pageable = PageRequest.of(0, 50);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(chatRoomRepository.searchByMemberId(actorId, "%hello!%!_world%", pageable))
                .thenReturn(new PageImpl<>(List.of(chat), pageable, 1));

        service.searchMine(actorId, "  Hello%_World  ", 0, 50);

        ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
        verify(chatRoomRepository).searchByMemberId(eq(actorId), pattern.capture(), eq(pageable));
        assertThat(pattern.getValue()).isEqualTo("%hello!%!_world%");
    }

    @Test
    void chatSearchRejectsBlankQueryAndInvalidPaging() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);

        assertThatThrownBy(() -> service.searchMine(actorId, "   ", 0, 50))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        assertThatThrownBy(() -> service.searchAll(UUID.randomUUID(), "test", -1, 50))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verifyNoInteractions(chatRoomRepository);
    }

    @Test
    void adminSearchesAllChats() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        PageRequest pageable = PageRequest.of(0, 50);
        when(chatRoomRepository.searchForListing("%group%", pageable))
                .thenReturn(new PageImpl<>(List.of(chat), pageable, 1));

        PageResponse<ChatResponse> response = service.searchAll(actorId, "Group", 0, 50);

        assertThat(response.items()).hasSize(1);
        verify(accessService).requireAdmin(actorId);
    }

    @Test
    void messageSearchWithoutChatIdUsesOnlyMembershipFilter() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.PRIVATE, actor);
        Message message = message(chat, actor);
        PageRequest pageable = PageRequest.of(0, 50);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(messageRepository.searchMine("%hello%", actorId, pageable))
                .thenReturn(new PageImpl<>(List.of(message), pageable, 1));
        when(attachmentRepository.findByMessageIdInOrderByCreatedAtAscIdAsc(anyList()))
                .thenReturn(List.of());

        MessagePageResponse response = service.searchMessages(actorId, "hello", null, 0, 50);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().text()).isEqualTo("Hello");
        verify(chatAccessService, never()).requireMember(any(), any());
        verify(messageRepository, never()).searchMineInChat(anyString(), any(), any(), any());
    }

    @Test
    void messageSearchWithChatIdChecksMembershipBeforeQuery() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.PRIVATE, actor);
        Message message = message(chat, actor);
        PageRequest pageable = PageRequest.of(0, 50);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(messageRepository.searchMineInChat("%hello%", actorId, chat.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(message), pageable, 1));
        when(attachmentRepository.findByMessageIdInOrderByCreatedAtAscIdAsc(anyList()))
                .thenReturn(List.of());

        MessagePageResponse response = service.searchMessages(
                actorId,
                "hello",
                chat.getId(),
                0,
                50
        );

        assertThat(response.items()).hasSize(1);
        verify(messageRepository).searchMineInChat(
                "%hello%",
                actorId,
                chat.getId(),
                pageable
        );
    }

    @Test
    void adminMessageSearchWithChatIdChecksChatExistence() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        PageRequest pageable = PageRequest.of(2, 100);
        when(chatAccessService.requireChat(chat.getId())).thenReturn(chat);
        when(messageRepository.searchAllInChat("%hello%", chat.getId(), pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        MessagePageResponse response = service.searchMessagesAsAdmin(
                actorId,
                "hello",
                chat.getId(),
                2,
                500
        );

        assertThat(response.items()).isEmpty();
        verify(accessService).requireAdmin(actorId);
        verify(chatAccessService).requireChat(chat.getId());
        verify(messageRepository).searchAllInChat("%hello%", chat.getId(), pageable);
    }

    @Test
    void editMessageUpdatesTextAndMarksEdited() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        Message message = message(chat, actor);

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(messageRepository.findByIdAndChatId(message.getId(), chat.getId()))
                .thenReturn(Optional.of(message));
        when(attachmentRepository.findByMessageId(message.getId())).thenReturn(List.of());

        var response = service.editMessage(
                actorId,
                chat.getId(),
                message.getId(),
                new UpdateMessageRequest("  Edited  ")
        );

        assertThat(message.getText()).isEqualTo("Edited");
        assertThat(message.getEditedAt()).isNotNull();
        assertThat(response.text()).isEqualTo("Edited");
        verify(messageRepository).flush();
        verify(eventPublisher).publish(any(ChatEventResponse.class));
    }

    @Test
    void editMessageRejectsForeignMessageForNonAdmin() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        User author = user();
        ChatRoom chat = chat(ChatType.GROUP, author);
        Message message = message(chat, author);

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(messageRepository.findByIdAndChatId(message.getId(), chat.getId()))
                .thenReturn(Optional.of(message));

        assertThatThrownBy(() -> service.editMessage(
                actorId,
                chat.getId(),
                message.getId(),
                new UpdateMessageRequest("Edited")
        ))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));

        verify(eventPublisher, never()).publish(any(ChatEventResponse.class));
    }

    @Test
    void deleteMessageRemovesAttachmentsAndPublishesEvent() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        Message message = message(chat, actor);
        MessageAttachment attachment = attachment(message, "chat-attachments/key.txt");

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(messageRepository.findByIdAndChatId(message.getId(), chat.getId()))
                .thenReturn(Optional.of(message));
        when(attachmentRepository.findByMessageId(message.getId()))
                .thenReturn(List.of(attachment));

        service.deleteMessage(actorId, chat.getId(), message.getId());

        verify(messageRepository).delete(message);
        verify(fileStorage).delete("chat-attachments/key.txt");
        verify(eventPublisher).publish(any(ChatEventResponse.class));
    }

    @Test
    void markReadRequiresMembership() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        when(accessService.requireActiveUser(actorId)).thenReturn(user());
        when(chatMemberRepository.findByChatIdAndUserId(chatId, actorId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(actorId, chatId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_CHAT_MEMBER"));
    }

    @Test
    void markReadUpdatesLastReadAt() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        ChatMember member = member(chat, actor);

        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(chatMemberRepository.findByChatIdAndUserId(chat.getId(), actorId))
                .thenReturn(Optional.of(member));
        when(chatAccessService.requireChat(chat.getId())).thenReturn(chat);
        when(chatMemberRepository.findByChatIdIn(anyList())).thenReturn(List.of(member));

        ChatResponse response = service.markRead(actorId, chat.getId());

        assertThat(member.getLastReadAt()).isNotNull();
        assertThat(response.id()).isEqualTo(chat.getId());
        verify(eventPublisher).publish(any(ChatEventResponse.class));
    }

    @Test
    void setTypingRequiresMembershipAndExplicitFlag() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        when(chatAccessService.requireMember(actorId, chatId))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));

        assertThatThrownBy(() -> service.setTyping(actorId, chatId, new TypingRequest(null)))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        verify(presenceService, never()).setTyping(any(), any(), anyBoolean());

        service.setTyping(actorId, chatId, new TypingRequest(true));
        verify(presenceService).setTyping(actorId, chat.getId(), true);
    }

    @Test
    void listPresenceReturnsSnapshotsForAllChatMembers() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        User peer = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        Instant lastSeen = Instant.now().minusSeconds(10);
        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(chatMemberRepository.findByChatId(chat.getId()))
                .thenReturn(List.of(member(chat, actor), member(chat, peer)));
        when(presenceService.snapshot(actor.getId()))
                .thenReturn(new UserPresenceResponse(actor.getId(), true, null));
        when(presenceService.snapshot(peer.getId()))
                .thenReturn(new UserPresenceResponse(peer.getId(), false, lastSeen));

        List<UserPresenceResponse> result = service.listPresence(actorId, chat.getId());

        assertThat(result)
                .extracting(UserPresenceResponse::userId)
                .containsExactlyInAnyOrder(actor.getId(), peer.getId());
        assertThat(result).anySatisfy(presence -> {
            assertThat(presence.userId()).isEqualTo(actor.getId());
            assertThat(presence.online()).isTrue();
        });
        assertThat(result).anySatisfy(presence -> {
            assertThat(presence.userId()).isEqualTo(peer.getId());
            assertThat(presence.online()).isFalse();
            assertThat(presence.lastSeen()).isEqualTo(lastSeen);
        });
    }

    @Test
    void sendMessageWithAttachmentsStoresFiles() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        byte[] content = "hello".getBytes();
        MockMultipartFile file = new MockMultipartFile(
                "files",
                "hello.txt",
                "text/plain",
                content
        );

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(fileStorage.store(anyString(), anyString(), anyString(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "chat-attachments/" + chat.getId() + "/file.txt",
                        "hello.txt",
                        "text/plain",
                        content.length
                ));

        var response = service.sendMessageWithAttachments(
                actorId,
                chat.getId(),
                null,
                List.of(file)
        );

        assertThat(response.attachments()).hasSize(1);
        assertThat(response.attachments().getFirst().fileName()).isEqualTo("hello.txt");
        verify(attachmentRepository).saveAll(anyList());
    }

    @Test
    void sendMessageWithAttachmentsCleansFilesWhenPersistenceFails() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        byte[] content = "hello".getBytes();
        MockMultipartFile file = new MockMultipartFile(
                "files",
                "hello.txt",
                "text/plain",
                content
        );

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(fileStorage.store(anyString(), anyString(), anyString(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "chat-attachments/" + chat.getId() + "/file.txt",
                        "hello.txt",
                        "text/plain",
                        content.length
                ));
        when(attachmentRepository.saveAll(anyList()))
                .thenThrow(new IllegalStateException("database is down"));

        assertThatThrownBy(() -> service.sendMessageWithAttachments(
                actorId,
                chat.getId(),
                null,
                List.of(file)
        )).isInstanceOf(IllegalStateException.class);

        verify(fileStorage).delete("chat-attachments/" + chat.getId() + "/file.txt");
    }

    @Test
    void tooManyAttachmentsAreRejected() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);
        List<org.springframework.web.multipart.MultipartFile> files = java.util.stream.IntStream
                .range(0, 11)
                .mapToObj(index -> (org.springframework.web.multipart.MultipartFile) new MockMultipartFile(
                        "files",
                        "file-" + index + ".txt",
                        "text/plain",
                        new byte[]{1}
                ))
                .toList();

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));

        assertThatThrownBy(() -> service.sendMessageWithAttachments(
                actorId,
                chat.getId(),
                null,
                files
        ))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("TOO_MANY_ATTACHMENTS"));

        verifyNoInteractions(fileStorage);
    }

    @Test
    void downloadAttachmentChecksMembershipBeforeLookup() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        UUID attachmentId = UUID.randomUUID();

        when(chatAccessService.requireMember(actorId, chatId))
                .thenThrow(new ForbiddenException("NOT_CHAT_MEMBER", "Вы не участник чата"));

        assertThatThrownBy(() -> service.downloadAttachment(actorId, chatId, attachmentId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_CHAT_MEMBER"));

        verifyNoInteractions(attachmentRepository);
    }

    @Test
    void downloadAttachmentReturnsNotFoundForForeignAttachment() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.GROUP, actor);

        when(chatAccessService.requireMember(actorId, chat.getId()))
                .thenReturn(new ChatAccessService.ChatAccess(actor, chat));
        when(attachmentRepository.findByIdAndMessageChatId(any(UUID.class), eq(chat.getId())))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.downloadAttachment(
                actorId,
                chat.getId(),
                UUID.randomUUID()
        ))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ATTACHMENT_NOT_FOUND"));
    }

    @Test
    void listMineEnrichesLastMessageAndUnreadCount() {
        UUID actorId = UUID.randomUUID();
        User actor = user();
        ChatRoom chat = chat(ChatType.PRIVATE, actor);
        Message last = message(chat, actor);
        last.setText("Last message");
        MessageRepository.UnreadCount unread = new MessageRepository.UnreadCount() {
            @Override
            public UUID getChatId() {
                return chat.getId();
            }

            @Override
            public long getUnreadCount() {
                return 3;
            }
        };

        PageRequest pageable = PageRequest.of(0, 50);
        when(accessService.requireActiveUser(actorId)).thenReturn(actor);
        when(chatRoomRepository.findAllByMemberId(actorId, pageable))
                .thenReturn(new PageImpl<>(List.of(chat), pageable, 1));
        when(chatMemberRepository.findByChatIdIn(anyList()))
                .thenReturn(List.of(member(chat, actor)));
        when(messageRepository.findLastMessageIds(anyList()))
                .thenReturn(List.of(last.getId()));
        when(messageRepository.findAllByIdIn(anyList())).thenReturn(List.of(last));
        when(attachmentRepository.findByMessageIdInOrderByCreatedAtAscIdAsc(anyList()))
                .thenReturn(List.of());
        when(messageRepository.countUnreadByChatIds(anyList(), eq(actorId)))
                .thenReturn(List.of(unread));

        PageResponse<ChatResponse> response = service.listMine(actorId, 0, 50);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().lastMessage()).isNotNull();
        assertThat(response.items().getFirst().lastMessage().text()).isEqualTo("Last message");
        assertThat(response.items().getFirst().unreadCount()).isEqualTo(3);
    }

    private Message message(ChatRoom chat, User sender) {
        Message message = new Message();
        ReflectionTestUtils.setField(message, "id", UUID.randomUUID());
        message.setChat(chat);
        message.setSender(sender);
        message.setText("Hello");
        return message;
    }

    private MessageRepository.UnreadCount unreadCount(UUID chatId, long count) {
        return new MessageRepository.UnreadCount() {
            @Override
            public UUID getChatId() {
                return chatId;
            }

            @Override
            public long getUnreadCount() {
                return count;
            }
        };
    }

    private MessageAttachment attachment(Message message, String fileKey) {
        MessageAttachment attachment = new MessageAttachment();
        ReflectionTestUtils.setField(attachment, "id", UUID.randomUUID());
        attachment.setMessage(message);
        attachment.setFileKey(fileKey);
        attachment.setFileName("file.txt");
        attachment.setContentType("text/plain");
        attachment.setSizeBytes(1);
        return attachment;
    }

    private ChatRoom chat(ChatType type, User createdBy) {
        ChatRoom chat = new ChatRoom();
        ReflectionTestUtils.setField(chat, "id", UUID.randomUUID());
        chat.setType(type);
        chat.setTitle("Chat");
        chat.setCreatedBy(createdBy);
        return chat;
    }

    private ChatMember member(ChatRoom chat, User user) {
        ChatMember member = new ChatMember();
        member.setChat(chat);
        member.setUser(user);
        return member;
    }

    private User user() {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        return user;
    }
}
