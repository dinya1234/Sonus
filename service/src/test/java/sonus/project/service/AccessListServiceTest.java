package sonus.project.service;

import sonus.project.dto.accesslist.AccessListEntryRequest;
import sonus.project.dto.accesslist.AccessListEntryResponse;
import sonus.project.entity.AccessListEntry;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessListServiceTest {

    @Mock
    private AccessListEntryRepository entryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private AccessListService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new AccessListService(entryRepository, accessService);
    }

    @Test
    void managerCreatesEntryForConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User manager = user(actorId);
        Concert concert = new Concert();
        allowManagerRole(actorId, concertId, manager);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(entryRepository.save(any(AccessListEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccessListEntryResponse response = service.create(
                actorId,
                concertId,
                new AccessListEntryRequest("  Ivan Petrov ", " +7 900 ", "  ")
        );

        assertThat(response.fullName()).isEqualTo("Ivan Petrov");
        assertThat(response.phone()).isEqualTo("+7 900");
        assertThat(response.note()).isNull();
        assertThat(response.used()).isFalse();
        assertThat(response.createdBy().id()).isEqualTo(actorId);
    }

    @Test
    void createRequiresGuestName() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerRole(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.create(
                actorId,
                concertId,
                new AccessListEntryRequest("  ", null, null)
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));

        verify(entryRepository, never()).save(any());
    }

    @Test
    void scannerMarksEntryAsUsed() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        User scanner = user(actorId);
        User creator = user(UUID.randomUUID());
        AccessListEntry entry = entry(entryId, creator);
        allowScanner(actorId, concertId, scanner);
        when(entryRepository.findForCheck(entryId, concertId)).thenReturn(Optional.of(entry));

        AccessListEntryResponse response = service.check(actorId, concertId, entryId);

        assertThat(response.used()).isTrue();
        assertThat(response.usedAt()).isNotNull();
        assertThat(response.checkedBy().id()).isEqualTo(actorId);
        assertThat(entry.isUsed()).isTrue();
        assertThat(entry.getCheckedBy()).isSameAs(scanner);
    }

    @Test
    void repeatedCheckIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        AccessListEntry entry = entry(entryId, user(UUID.randomUUID()));
        entry.setUsed(true);
        allowScanner(actorId, concertId, user(actorId));
        when(entryRepository.findForCheck(entryId, concertId)).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> service.check(actorId, concertId, entryId))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("ACCESS_LIST_ENTRY_ALREADY_USED"));
    }

    @Test
    void checkingUnknownEntryReturnsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        allowScanner(actorId, concertId, user(actorId));
        when(entryRepository.findForCheck(entryId, concertId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.check(actorId, concertId, entryId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode())
                                .isEqualTo("ACCESS_LIST_ENTRY_NOT_FOUND"));
    }

    @Test
    void managerListUsesConcertScope() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(entryRepository.findByConcertIdOrderByUsedAscFullNameAsc(concertId))
                .thenReturn(List.of(entry(UUID.randomUUID(), user(UUID.randomUUID()))));

        List<AccessListEntryResponse> response = service.listForManager(actorId, concertId);

        assertThat(response).hasSize(1);
        verify(entryRepository).findByConcertIdOrderByUsedAscFullNameAsc(concertId);
    }

    @Test
    void updateRequiresExistingEntry() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID entryId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId, user(actorId));
        when(entryRepository.findByIdAndConcertId(entryId, concertId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(
                actorId,
                concertId,
                entryId,
                new AccessListEntryRequest("Guest", null, null)
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("ACCESS_LIST_ENTRY_NOT_FOUND"));
    }

    private void allowScanner(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.SCAN, ConcertRole.CONCERT_ADMIN, ConcertRole.MANAGER),
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
    }

    private void allowManagerRole(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
        when(employmentRepository.existsByUserIdAndConcertIdAndRoleInAndStatus(
                actorId,
                concertId,
                List.of(ConcertRole.MANAGER),
                EmploymentStatus.ACTIVE
        )).thenReturn(true);
    }

    private void allowManagerOfConcert(UUID actorId, UUID concertId, User user) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user));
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
    }

    private User user(UUID id) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id);
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        return user;
    }

    private AccessListEntry entry(UUID id, User creator) {
        AccessListEntry entry = new AccessListEntry();
        ReflectionTestUtils.setField(entry, "id", id);
        entry.setCreatedBy(creator);
        entry.setFullName("Guest");
        return entry;
    }
}
