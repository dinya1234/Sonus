package gng.project.service;

import gng.project.entity.ChatRoom;
import gng.project.entity.ChatType;
import gng.project.entity.Concert;
import gng.project.entity.ConcertRole;
import gng.project.entity.EmploymentStatus;
import gng.project.entity.User;
import gng.project.exception.ConflictException;
import gng.project.exception.ForbiddenException;
import gng.project.repository.ChatMemberRepository;
import gng.project.repository.ChatRoomRepository;
import gng.project.repository.ConcertRepository;
import gng.project.repository.EmploymentRepository;
import gng.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatAccessServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ChatMemberRepository chatMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private ChatAccessService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService concertAccessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new ChatAccessService(
                chatRoomRepository,
                chatMemberRepository,
                concertAccessService
        );
    }

    @Test
    void adminCanAccessAnyChatWithoutMembership() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user(false, true));
        UUID chatId = chat.getId();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, true)));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));

        ChatAccessService.ChatAccess access = service.requireMember(actorId, chatId);

        assertThat(access.chat()).isSameAs(chat);
        verify(chatMemberRepository, never()).existsByChatIdAndUserId(anyUuid(), anyUuid());
    }

    @Test
    void memberCanAccessChat() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user(false, true));
        UUID chatId = chat.getId();
        User actor = user(false, false);
        ReflectionTestUtils.setField(actor, "id", actorId);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(chatMemberRepository.existsByChatIdAndUserId(chatId, actorId)).thenReturn(true);
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));

        ChatAccessService.ChatAccess access = service.requireMember(actorId, chatId);

        assertThat(access.chat()).isSameAs(chat);
        assertThat(access.actor().getId()).isEqualTo(actorId);
    }

    @Test
    void nonMemberIsRejectedBeforeChatLookup() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(chatMemberRepository.existsByChatIdAndUserId(chatId, actorId)).thenReturn(false);

        assertThatThrownBy(() -> service.requireMember(actorId, chatId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_CHAT_MEMBER"));

        verify(chatRoomRepository, never()).findById(chatId);
    }

    @Test
    void regularEmployeeCannotManageGeneralGroup() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user(false, true));
        UUID chatId = chat.getId();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.requireGroupManager(actorId, chatId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("MANAGER_REQUIRED"));
    }

    @Test
    void platformManagerCanManageGeneralGroup() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.GROUP, user(false, true));
        UUID chatId = chat.getId();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(true, false)));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));

        assertThat(service.requireGroupManager(actorId, chatId).chat()).isSameAs(chat);
    }

    @Test
    void concertManagerCanManageConcertGroup() {
        UUID actorId = UUID.randomUUID();
        Concert concert = concert();
        ChatRoom chat = chat(ChatType.GROUP, user(false, true));
        chat.setConcert(concert);
        UUID chatId = chat.getId();
        User actor = user(false, false);
        ReflectionTestUtils.setField(actor, "id", actorId);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concert.getId(),
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId,
                concert.getId(),
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);

        assertThat(service.requireGroupManager(actorId, chatId).chat()).isSameAs(chat);
    }

    @Test
    void privateChatCannotBeEdited() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.PRIVATE, user(false, false));
        UUID chatId = chat.getId();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(true, false)));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.requireGroupManager(actorId, chatId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_GROUP_CHAT"));
    }

    @Test
    void privateChatCreatorCanDeleteChat() {
        UUID actorId = UUID.randomUUID();
        User creator = user(false, false);
        ReflectionTestUtils.setField(creator, "id", actorId);
        ChatRoom chat = chat(ChatType.PRIVATE, creator);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(creator));
        when(chatRoomRepository.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThat(service.requireDeletable(actorId, chat.getId()).chat()).isSameAs(chat);
    }

    @Test
    void nonCreatorCannotDeletePrivateChat() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.PRIVATE, user(false, false));

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(chatRoomRepository.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThatThrownBy(() -> service.requireDeletable(actorId, chat.getId()))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));
    }

    @Test
    void adminCanDeletePrivateChat() {
        UUID actorId = UUID.randomUUID();
        ChatRoom chat = chat(ChatType.PRIVATE, user(false, false));

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, true)));
        when(chatRoomRepository.findById(chat.getId())).thenReturn(Optional.of(chat));

        assertThat(service.requireDeletable(actorId, chat.getId()).chat()).isSameAs(chat);
    }

    @Test
    void missingChatIsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, true)));
        when(chatRoomRepository.findById(chatId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireMember(actorId, chatId))
                .hasMessageContaining("Чат не найден");
    }

    @Test
    void blockedUserIsRejectedBeforeChatLookup() {
        UUID actorId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        User blocked = user(false, false);
        blocked.setBlocked(true);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(blocked));

        assertThatThrownBy(() -> service.requireMember(actorId, chatId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));

        verifyNoInteractions(chatMemberRepository, chatRoomRepository);
    }

    private ChatRoom chat(ChatType type, User createdBy) {
        ChatRoom chat = new ChatRoom();
        ReflectionTestUtils.setField(chat, "id", UUID.randomUUID());
        chat.setType(type);
        chat.setCreatedBy(createdBy);
        return chat;
    }

    private Concert concert() {
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", UUID.randomUUID());
        concert.setTitle("Concert");
        concert.setCity("City");
        concert.setVenue("Venue");
        return concert;
    }

    private User user(boolean manager, boolean admin) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail(UUID.randomUUID() + "@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        user.setManager(manager);
        user.setAdmin(admin);
        return user;
    }

    private UUID anyUuid() {
        return org.mockito.ArgumentMatchers.any(UUID.class);
    }
}
