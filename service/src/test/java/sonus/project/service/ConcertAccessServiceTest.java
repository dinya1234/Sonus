package sonus.project.service;

import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.ForbiddenException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcertAccessServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private ConcertAccessService service;

    @BeforeEach
    void setUp() {
        service = new ConcertAccessService(userRepository, concertRepository, employmentRepository);
    }

    @Test
    void adminBypassesEmploymentCheck() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, true)));

        service.requireAccess(actorId, concertId);

        verifyNoInteractions(employmentRepository);
    }

    @Test
    void assignedUserHasAccess() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);

        service.requireAccess(actorId, concertId);
    }

    @Test
    void userWithoutEmploymentIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        assertThatThrownBy(() -> service.requireAccess(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_ASSIGNED"));
    }

    @Test
    void managerOfConcertRequiresManagerRole() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId,
                concertId,
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        assertThatThrownBy(() -> service.requireManagerOfConcert(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));
    }

    @Test
    void managerOfConcertPassesWithManagerRole() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId,
                concertId,
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);

        service.requireManagerOfConcert(actorId, concertId);
    }

    @Test
    void anyRoleAcceptsOneOfRequiredRoles() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                eq(actorId),
                eq(concertId),
                anyCollection(),
                eq(EmploymentStatus.ACTIVE)
        )).thenReturn(true);

        service.requireAnyRole(actorId, concertId, ConcertRole.SCAN, ConcertRole.MERCH);
    }

    @Test
    void blockedUserIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User blocked = user(false, false);
        blocked.setBlocked(true);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(blocked));

        assertThatThrownBy(() -> service.requireAccess(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));
    }

    @Test
    void nonAdminCannotRequireAdmin() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));

        assertThatThrownBy(() -> service.requireAdmin(actorId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));
    }

    private User user(boolean manager, boolean admin) {
        User user = new User();
        user.setEmail("test@example.com");
        user.setFirstName("Test");
        user.setLastName("User");
        user.setManager(manager);
        user.setAdmin(admin);
        return user;
    }
}
