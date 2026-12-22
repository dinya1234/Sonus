package sonus.project.service;

import sonus.project.dto.employment.AssignEmploymentRequest;
import sonus.project.dto.employment.EmploymentResponse;
import sonus.project.dto.employment.UpdateEmploymentRoleRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmploymentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private EmploymentService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new EmploymentService(employmentRepository, accessService);
    }

    @Test
    void adminCanAssignManagerRole() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User admin = user(false, true);
        User target = user(false, false);
        Concert concert = new Concert();

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetId,
                concertId,
                ConcertRole.MANAGER,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        EmploymentResponse response = service.assign(
                actorId,
                concertId,
                new AssignEmploymentRequest(targetId, ConcertRole.MANAGER)
        );

        assertThat(response.role()).isEqualTo(ConcertRole.MANAGER);
        assertThat(response.user().email()).isEqualTo("test@example.com");
        verify(employmentRepository).lockAssignment(
                "employment:" + concertId + ":" + targetId + ":MANAGER"
        );
    }

    @Test
    void managerCannotAssignManagerRole() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(true, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));

        assertThatThrownBy(() -> service.assign(
                actorId,
                concertId,
                new AssignEmploymentRequest(targetId, ConcertRole.MANAGER)
        )).isInstanceOfSatisfying(ForbiddenException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));

        verify(userRepository, never()).findById(targetId);
        verify(concertRepository, never()).findById(concertId);
    }

    @Test
    void managerCanAssignWorkingRole() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(true, false);
        User target = user(false, false);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetId,
                concertId,
                ConcertRole.SCAN,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        EmploymentResponse response = service.assign(
                actorId,
                concertId,
                new AssignEmploymentRequest(targetId, ConcertRole.SCAN)
        );

        assertThat(response.role()).isEqualTo(ConcertRole.SCAN);
    }

    @Test
    void duplicateRoleAssignmentIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(true, false);
        User target = user(false, false);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetId,
                concertId,
                ConcertRole.SCAN,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);

        assertThatThrownBy(() -> service.assign(
                actorId,
                concertId,
                new AssignEmploymentRequest(targetId, ConcertRole.SCAN)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_EXISTS"));

        verify(employmentRepository, never()).save(any());
    }

    @Test
    void cancelledEmploymentIsReactivatedOnAssign() {
        UUID actorId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(true, false);
        User target = user(false, false);
        Concert concert = new Concert();

        Employment cancelled = new Employment();
        cancelled.setUser(target);
        cancelled.setConcert(concert);
        cancelled.setRole(ConcertRole.SCAN);
        cancelled.setStatus(EmploymentStatus.CANCELLED);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetId,
                concertId,
                ConcertRole.SCAN,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);
        when(employmentRepository.findByUserIdAndConcertIdAndRole(
                targetId,
                concertId,
                ConcertRole.SCAN
        )).thenReturn(Optional.of(cancelled));

        EmploymentResponse response = service.assign(
                actorId,
                concertId,
                new AssignEmploymentRequest(targetId, ConcertRole.SCAN)
        );

        assertThat(response.status()).isEqualTo(EmploymentStatus.ACTIVE);
        assertThat(cancelled.getStatus()).isEqualTo(EmploymentStatus.ACTIVE);
        verify(employmentRepository).save(cancelled);
    }

    @Test
    void managerCannotRemoveManagerEmployment() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        User manager = user(true, false);

        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        Employment employment = mock(Employment.class);
        when(employment.getConcert()).thenReturn(concert);
        when(employment.getRole()).thenReturn(ConcertRole.MANAGER);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.remove(actorId, concertId, employmentId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));

        verify(employmentRepository, never()).delete(any());
    }

    @Test
    void unauthorizedUserCannotProbeEmploymentExistenceOnRemove() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        User stranger = user(false, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(stranger));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        assertThatThrownBy(() -> service.remove(actorId, concertId, employmentId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_ASSIGNED"));

        verify(employmentRepository, never()).findById(employmentId);
        verify(employmentRepository, never()).delete(any());
    }

    @Test
    void managerCannotPromoteEmployeeToManager() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        User manager = user(true, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));

        assertThatThrownBy(() -> service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.MANAGER)
        )).isInstanceOfSatisfying(ForbiddenException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));

        verify(employmentRepository, never()).findById(employmentId);
    }

    @Test
    void unchangedRoleStillRequiresAuthorization() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        User stranger = user(false, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(stranger));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        assertThatThrownBy(() -> service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.SCAN)
        )).isInstanceOfSatisfying(ForbiddenException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("NOT_ASSIGNED"));

        verify(employmentRepository, never()).findById(employmentId);
    }

    @Test
    void managerCanChangeWorkingRole() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        User manager = user(true, false);

        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        Employment employment = new Employment();
        employment.setConcert(concert);
        employment.setRole(ConcertRole.SCAN);
        employment.setStatus(EmploymentStatus.ACTIVE);
        User target = user(false, false);
        org.springframework.test.util.ReflectionTestUtils.setField(target, "id", targetUserId);
        employment.setUser(target);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetUserId,
                concertId,
                ConcertRole.MERCH,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        EmploymentResponse response = service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.MERCH)
        );

        assertThat(response.role()).isEqualTo(ConcertRole.MERCH);
    }

    @Test
    void removeCancelsEmploymentInsteadOfDeleting() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        User manager = user(true, false);

        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        Employment employment = new Employment();
        employment.setConcert(concert);
        employment.setRole(ConcertRole.SCAN);
        employment.setStatus(EmploymentStatus.ACTIVE);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));

        service.remove(actorId, concertId, employmentId);

        assertThat(employment.getStatus()).isEqualTo(EmploymentStatus.CANCELLED);
        verify(employmentRepository, never()).delete(any());
    }

    @Test
    void updateRoleRejectsInactiveEmployment() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        User manager = user(true, false);

        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        Employment employment = new Employment();
        employment.setConcert(concert);
        employment.setRole(ConcertRole.SCAN);
        employment.setStatus(EmploymentStatus.CANCELLED);
        User target = user(false, false);
        org.springframework.test.util.ReflectionTestUtils.setField(target, "id", targetUserId);
        employment.setUser(target);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.MERCH)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_ACTIVE"));
    }

    @Test
    void updateRoleRejectsInactiveEmploymentEvenWhenRoleIsUnchanged() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        Employment employment = new Employment();
        employment.setConcert(concert);
        employment.setRole(ConcertRole.SCAN);
        employment.setStatus(EmploymentStatus.CANCELLED);
        employment.setUser(user(false, false));

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(true, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId, concertId, EmploymentStatus.ACTIVE)).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId, concertId, ConcertRole.MANAGER, EmploymentStatus.ACTIVE)).thenReturn(true);
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.SCAN)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_ACTIVE"));
    }

    @Test
    void updateRoleRejectsBlockedUser() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);
        User target = user(false, false);
        target.setBlocked(true);
        Employment employment = new Employment();
        employment.setConcert(concert);
        employment.setUser(target);
        employment.setRole(ConcertRole.SCAN);
        employment.setStatus(EmploymentStatus.ACTIVE);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(true, false)));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId, concertId, EmploymentStatus.ACTIVE)).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                actorId, concertId, ConcertRole.MANAGER, EmploymentStatus.ACTIVE)).thenReturn(true);
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.MERCH)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("USER_BLOCKED"));
    }

    @Test
    void updateRoleReactivatesPreviouslyCancelledRole() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID employmentId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        User manager = user(true, false);
        User target = user(false, false);
        org.springframework.test.util.ReflectionTestUtils.setField(target, "id", targetUserId);

        Concert concert = mock(Concert.class);
        when(concert.getId()).thenReturn(concertId);

        Employment current = new Employment();
        current.setConcert(concert);
        current.setUser(target);
        current.setRole(ConcertRole.SCAN);
        current.setStatus(EmploymentStatus.ACTIVE);

        Employment cancelledMerch = new Employment();
        cancelledMerch.setConcert(concert);
        cancelledMerch.setUser(target);
        cancelledMerch.setRole(ConcertRole.MERCH);
        cancelledMerch.setStatus(EmploymentStatus.CANCELLED);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(manager));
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
        when(employmentRepository.findById(employmentId)).thenReturn(Optional.of(current));
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleAndStatus(
                targetUserId,
                concertId,
                ConcertRole.MERCH,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);
        when(employmentRepository.findByUserIdAndConcertIdAndRole(
                targetUserId,
                concertId,
                ConcertRole.MERCH
        )).thenReturn(Optional.of(cancelledMerch));

        EmploymentResponse response = service.updateRole(
                actorId,
                concertId,
                employmentId,
                new UpdateEmploymentRoleRequest(ConcertRole.MERCH)
        );

        assertThat(response.role()).isEqualTo(ConcertRole.MERCH);
        assertThat(response.status()).isEqualTo(EmploymentStatus.ACTIVE);
        assertThat(cancelledMerch.getStatus()).isEqualTo(EmploymentStatus.ACTIVE);
        assertThat(current.getStatus()).isEqualTo(EmploymentStatus.CANCELLED);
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
