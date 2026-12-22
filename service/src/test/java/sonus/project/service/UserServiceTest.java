package sonus.project.service;

import sonus.project.dto.common.PageResponse;
import sonus.project.dto.user.CreateUserRequest;
import sonus.project.dto.user.UpdateProfileRequest;
import sonus.project.dto.user.UserResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    @Mock
    private FileStorage fileStorage;

    @Mock
    private PresenceService presenceService;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new UserService(
                userRepository,
                passwordEncoder,
                accessService,
                fileStorage,
                presenceService
        );
    }

    @Test
    void updateProfileTrimsAndClearsBlankOptionalFields() {
        UUID userId = UUID.randomUUID();
        User user = user();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserResponse response = service.updateProfile(
                userId,
                new UpdateProfileRequest("  Ivan ", " Petrov ", "  ", "  ")
        );

        assertThat(response.firstName()).isEqualTo("Ivan");
        assertThat(response.lastName()).isEqualTo("Petrov");
        assertThat(response.phone()).isNull();
        assertThat(response.avatarUrl()).isNull();
    }

    @Test
    void updateProfileRejectsBlankFirstName() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));

        assertThatThrownBy(() -> service.updateProfile(
                userId,
                new UpdateProfileRequest(" ", "Petrov", null, null)
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void nonAdminCannotListUsers() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));

        assertThatThrownBy(() -> service.listUsers(actorId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));
    }

    @Test
    void adminCreatesManagerUserWithBcryptHashedPassword() {
        UUID actorId = UUID.randomUUID();
        User admin = user();
        admin.setAdmin(true);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmailIgnoreCase("manager@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123"))
                .thenAnswer(invocation -> new BCryptPasswordEncoder(4).encode(invocation.getArgument(0)));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        UserResponse response = service.createUser(actorId, new CreateUserRequest(
                " Manager@Example.com ",
                "password123",
                " New ",
                " Manager ",
                " +79001234567 ",
                true
        ));

        assertThat(response.email()).isEqualTo("manager@example.com");
        assertThat(response.firstName()).isEqualTo("New");
        assertThat(response.lastName()).isEqualTo("Manager");
        assertThat(response.phone()).isEqualTo("+79001234567");
        assertThat(response.isManager()).isTrue();
        assertThat(response.isAdmin()).isFalse();
        assertThat(response.isBlocked()).isFalse();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        String passwordHash = captor.getValue().getPasswordHash();
        assertThat(passwordHash).startsWith("$2");
        assertThat(new BCryptPasswordEncoder().matches("password123", passwordHash)).isTrue();
    }

    @Test
    void nonAdminCannotCreateUser() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));

        assertThatThrownBy(() -> service.createUser(actorId, new CreateUserRequest(
                "manager@example.com",
                "password123",
                "New",
                "Manager",
                null,
                true
        )))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void createUserRejectsDuplicateEmail() {
        UUID actorId = UUID.randomUUID();
        User admin = user();
        admin.setAdmin(true);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmailIgnoreCase("manager@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(actorId, new CreateUserRequest(
                "manager@example.com",
                "password123",
                "New",
                "Manager",
                null,
                false
        )))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("EMAIL_ALREADY_EXISTS"));

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void anyEmployeeCanSearchDirectory() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));
        when(userRepository.searchActive(eq("%ivan%"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(
                        List.of(user()),
                        PageRequest.of(0, 100),
                        1
                ));

        PageResponse<UserSummaryResponse> response = service.searchDirectory(
                actorId,
                "  IVAN  ",
                0,
                500
        );

        assertThat(response.items()).hasSize(1);
        assertThat(response.size()).isEqualTo(100);
        assertThat(response.totalElements()).isEqualTo(1);
        verify(userRepository).searchActive(eq("%ivan%"), any(Pageable.class));
    }

    @Test
    void directoryQueryEscapesLikeWildcards() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));
        when(userRepository.searchActive(anyString(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 50), 0));

        service.searchDirectory(actorId, " a_%b\\c ", 0, 50);

        verify(userRepository).searchActive(eq("%a\\_\\%b\\\\c%"), any(Pageable.class));
    }

    @Test
    void blankDirectoryQueryListsEmployeesAlphabetically() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));
        when(userRepository.findByBlockedFalseOrderByLastNameAscFirstNameAsc(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user()), PageRequest.of(0, 50), 1));

        PageResponse<UserSummaryResponse> response = service.searchDirectory(
                actorId,
                "   ",
                0,
                50
        );

        assertThat(response.items()).hasSize(1);
        verify(userRepository).findByBlockedFalseOrderByLastNameAscFirstNameAsc(
                any(Pageable.class)
        );
    }

    @Test
    void negativeDirectoryPageIsRejected() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));

        assertThatThrownBy(() -> service.searchDirectory(actorId, null, -1, 50))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void directorySummaryIncludesUploadedAvatarUrl() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User target = user();
        ReflectionTestUtils.setField(target, "id", targetId);
        target.setAvatarKey("avatars/" + targetId + "/avatar.png");

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user()));
        when(userRepository.findByBlockedFalseOrderByLastNameAscFirstNameAsc(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(target), PageRequest.of(0, 50), 1));

        PageResponse<UserSummaryResponse> response = service.searchDirectory(
                actorId,
                null,
                0,
                50
        );

        assertThat(response.items().getFirst().avatarUrl())
                .isEqualTo("/api/v1/users/" + targetId + "/avatar");
    }

    @Test
    void adminCannotBlockSelf() {
        UUID actorId = UUID.randomUUID();
        User admin = user();
        admin.setAdmin(true);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.setBlocked(actorId, actorId, true))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("CANNOT_BLOCK_SELF"));
    }

    @Test
    void blockingPublishesOfflineForTarget() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User admin = user();
        ReflectionTestUtils.setField(admin, "id", actorId);
        admin.setAdmin(true);
        User target = user();
        ReflectionTestUtils.setField(target, "id", targetId);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));

        service.setBlocked(actorId, targetId, true);

        assertThat(target.isBlocked()).isTrue();
        verify(presenceService).markOffline(targetId);
    }

    @Test
    void adminCanGrantManagerFlag() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User admin = user();
        admin.setAdmin(true);
        User target = user();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));

        UserResponse response = service.setManager(actorId, targetId, true);

        assertThat(response.isManager()).isTrue();
        assertThat(target.isManager()).isTrue();
    }

    @Test
    void uploadAvatarKeepsExternalUrlForFallback() {
        UUID userId = UUID.randomUUID();
        User user = user();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setAvatarUrl("https://example.com/avatar.png");
        byte[] content = pngBytes();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                "image/png",
                content
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(fileStorage.store(anyString(), anyString(), anyString(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "avatars/" + userId + "/avatar.png",
                        "avatar.png",
                        "image/png",
                        content.length
                ));

        UserResponse response = service.uploadAvatar(userId, file);

        assertThat(user.getAvatarKey()).isEqualTo("avatars/" + userId + "/avatar.png");
        assertThat(user.getAvatarUrl()).isEqualTo("https://example.com/avatar.png");
        assertThat(response.avatarUrl())
                .isEqualTo("/api/v1/users/" + userId + "/avatar");
        verify(userRepository).findForUpdate(userId);
    }

    @Test
    void uploadAvatarDeletesPreviousFile() {
        UUID userId = UUID.randomUUID();
        User user = user();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setAvatarKey("avatars/" + userId + "/old.png");
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "new.png",
                "image/png",
                pngBytes()
        );

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(fileStorage.store(anyString(), anyString(), anyString(), any()))
                .thenReturn(new FileStorage.StoredFile(
                        "avatars/" + userId + "/new.png",
                        "new.png",
                        "image/png",
                        3
                ));

        service.uploadAvatar(userId, file);

        verify(fileStorage).delete("avatars/" + userId + "/old.png");
    }

    @Test
    void uploadAvatarRejectsEmptyFile() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));
        MockMultipartFile empty = new MockMultipartFile(
                "file",
                "empty.png",
                "image/png",
                new byte[0]
        );

        assertThatThrownBy(() -> service.uploadAvatar(userId, empty))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_REQUIRED"));

        verifyNoInteractions(fileStorage);
    }

    @Test
    void uploadAvatarRejectsNonImageContent() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                "image/png",
                "<html><script>alert(1)</script></html>".getBytes()
        );

        assertThatThrownBy(() -> service.uploadAvatar(userId, file))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_IMAGE"));

        verifyNoInteractions(fileStorage);
    }

    @Test
    void deleteAvatarClearsKeyAndRestoresExternalUrl() {
        UUID userId = UUID.randomUUID();
        User user = user();
        user.setAvatarKey("avatars/" + userId + "/avatar.png");
        user.setAvatarUrl("https://example.com/avatar.png");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        service.deleteAvatar(userId);

        verify(userRepository).findForUpdate(userId);
        assertThat(user.getAvatarKey()).isNull();
        assertThat(user.getAvatarUrl()).isEqualTo("https://example.com/avatar.png");
        verify(fileStorage).delete("avatars/" + userId + "/avatar.png");
    }

    @Test
    void deleteAvatarWithoutFileDoesNothing() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user()));

        service.deleteAvatar(userId);

        verifyNoInteractions(fileStorage);
    }

    @Test
    void loadAvatarReturnsStoredFile() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User actor = user();
        ReflectionTestUtils.setField(actor, "id", actorId);
        User target = user();
        target.setAvatarKey("avatars/" + targetId + "/avatar.png");
        ByteArrayResource resource = new ByteArrayResource(new byte[]{1, 2, 3});

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(fileStorage.load("avatars/" + targetId + "/avatar.png")).thenReturn(resource);

        assertThat(service.loadAvatar(actorId, targetId)).isSameAs(resource);
    }

    private User user() {
        User user = new User();
        user.setEmail("test@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        return user;
    }

    private byte[] pngBytes() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3
        };
    }
}
