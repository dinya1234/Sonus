package sonus.project.service;

import sonus.project.dto.common.PageResponse;
import sonus.project.dto.concert.ConcertPinnedInfoRequest;
import sonus.project.dto.concert.ConcertRequest;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.dto.concert.ConcertStatusRequest;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.ForbiddenException;
import sonus.project.repository.ConcertDocumentRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcertServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    @Mock
    private ConcertDocumentRepository documentRepository;

    @Mock
    private FileStorage fileStorage;

    private ConcertService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new ConcertService(
                concertRepository,
                employmentRepository,
                accessService,
                documentRepository,
                fileStorage
        );
    }

    @Test
    void createAsManagerCreatesDraftAndManagerEmployment() {
        UUID actorId = UUID.randomUUID();
        User actor = user(true, false);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));

        ConcertResponse response = service.create(actorId, concertRequest());

        assertThat(response.title()).isEqualTo("Title");
        assertThat(response.city()).isEqualTo("City");
        assertThat(response.status()).isEqualTo(ConcertStatus.DRAFT);

        ArgumentCaptor<Employment> captor = ArgumentCaptor.forClass(Employment.class);
        verify(employmentRepository).save(captor.capture());
        Employment employment = captor.getValue();
        assertThat(employment.getRole()).isEqualTo(ConcertRole.MANAGER);
        assertThat(employment.getStatus()).isEqualTo(EmploymentStatus.ACTIVE);
        assertThat(employment.getUser()).isSameAs(actor);
    }

    @Test
    void createAsRegularEmployeeIsForbidden() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));

        assertThatThrownBy(() -> service.create(actorId, concertRequest()))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("MANAGER_REQUIRED"));

        verify(concertRepository, never()).save(any());
    }

    @Test
    void publishedConcertCannotBeEdited() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(true, false);
        Concert concert = concert(ConcertStatus.PUBLISHED, actor);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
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

        assertThatThrownBy(() -> service.update(actorId, concertId, concertRequest()))
                .isInstanceOfSatisfying(ConflictException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("CONCERT_NOT_EDITABLE"));
    }

    @Test
    void draftConcertCanBePublished() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(true, false);
        Concert concert = concert(ConcertStatus.DRAFT, actor);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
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

        ConcertResponse response = service.changeStatus(
                actorId,
                concertId,
                new ConcertStatusRequest(ConcertStatus.PUBLISHED)
        );

        assertThat(response.status()).isEqualTo(ConcertStatus.PUBLISHED);
        verify(concertRepository).findForUpdate(concertId);
    }

    @Test
    void publishedConcertCannotReturnToDraft() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(true, false);
        Concert concert = concert(ConcertStatus.PUBLISHED, actor);

        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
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

        assertThatThrownBy(() -> service.changeStatus(
                actorId,
                concertId,
                new ConcertStatusRequest(ConcertStatus.DRAFT)
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void userWithoutEmploymentCannotReadConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(false, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(employmentRepository.existsByUserIdAndConcertIdAndStatus(
                actorId,
                concertId,
                EmploymentStatus.ACTIVE
        )).thenReturn(false);

        assertThatThrownBy(() -> service.get(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("NOT_ASSIGNED"));

        verify(concertRepository, never()).findById(concertId);
    }

    @Test
    void nonAdminCannotDeleteConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, false)));

        assertThatThrownBy(() -> service.delete(actorId, concertId))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("ADMIN_REQUIRED"));

        verify(concertRepository, never()).delete(any());
    }

    @Test
    void concertListKeepsDatabaseOrderAndReturnsPageMetadata() {
        UUID actorId = UUID.randomUUID();
        User admin = user(false, true);

        Concert farFuture = concert(ConcertStatus.PUBLISHED, admin);
        farFuture.setTitle("farFuture");
        Concert nearFuture = concert(ConcertStatus.PUBLISHED, admin);
        nearFuture.setTitle("nearFuture");
        Concert recentPast = concert(ConcertStatus.COMPLETED, admin);
        recentPast.setTitle("recentPast");
        Concert oldPast = concert(ConcertStatus.COMPLETED, admin);
        oldPast.setTitle("oldPast");

        PageRequest pageable = PageRequest.of(1, 2);
        when(userRepository.findById(actorId)).thenReturn(Optional.of(admin));
        when(concertRepository.findAllForListing(any(Instant.class), eq(pageable)))
                .thenReturn(new PageImpl<>(
                        List.of(farFuture, recentPast), pageable, 4
                ));

        PageResponse<ConcertResponse> response = service.listVisible(actorId, 1, 2);

        assertThat(response.items())
                .extracting(ConcertResponse::title)
                .containsExactly("farFuture", "recentPast");
        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(4);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.hasNext()).isFalse();
        assertThat(response.hasPrevious()).isTrue();
    }

    @Test
    void employeeConcertListUsesActiveEmploymentsQuery() {
        UUID actorId = UUID.randomUUID();
        User actor = user(false, false);
        PageRequest pageable = PageRequest.of(0, 50);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(concertRepository.findVisibleForUser(
                eq(actorId), eq(EmploymentStatus.ACTIVE), any(Instant.class), eq(pageable)
        )).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        PageResponse<ConcertResponse> response = service.listVisible(actorId, 0, 50);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalElements()).isZero();
        verify(concertRepository, never()).findAllForListing(any(), any());
    }

    @Test
    void concertListRejectsInvalidPaging() {
        UUID actorId = UUID.randomUUID();
        when(userRepository.findById(actorId)).thenReturn(Optional.of(user(false, true)));

        assertThatThrownBy(() -> service.listVisible(actorId, -1, 10))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        assertThatThrownBy(() -> service.listVisible(actorId, 0, 0))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
        verify(concertRepository, never()).findAllForListing(any(), any());
    }

    @Test
    void managerUpdatesPinnedInfoInAnyConcertStatus() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(true, false);
        Concert concert = concert(ConcertStatus.PUBLISHED, actor);
        allowManager(actorId, concertId, actor);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));

        ConcertResponse response = service.updatePinnedInfo(
                actorId,
                concertId,
                new ConcertPinnedInfoRequest(" 18:00 двери\n19:00 выступление ", " +7 999 ")
        );

        assertThat(concert.getPinnedText()).isEqualTo("18:00 двери\n19:00 выступление");
        assertThat(concert.getContacts()).isEqualTo("+7 999");
        assertThat(response.pinnedText()).isEqualTo("18:00 двери\n19:00 выступление");
        assertThat(response.contacts()).isEqualTo("+7 999");
    }

    @Test
    void pinnedInfoUpdateChecksAccessBeforeConcertLookup() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(false, false);

        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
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

        assertThatThrownBy(() -> service.updatePinnedInfo(
                actorId,
                concertId,
                new ConcertPinnedInfoRequest("Тайминг", "Контакты")
        )).isInstanceOfSatisfying(ForbiddenException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("ACCESS_DENIED"));

        verify(concertRepository, never()).findById(concertId);
    }

    @Test
    void pinnedInfoUpdateRejectsTooLongText() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User actor = user(true, false);
        allowManager(actorId, concertId, actor);
        when(concertRepository.findById(concertId))
                .thenReturn(Optional.of(concert(ConcertStatus.DRAFT, actor)));

        assertThatThrownBy(() -> service.updatePinnedInfo(
                actorId,
                concertId,
                new ConcertPinnedInfoRequest("x".repeat(8001), null)
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    private void allowManager(UUID actorId, UUID concertId, User actor) {
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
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

    private ConcertRequest concertRequest() {
        return new ConcertRequest(
                " Title ",
                " Description ",
                " City ",
                " Venue ",
                Instant.parse("2026-11-03T18:00:00Z")
        );
    }

    private Concert concert(ConcertStatus status, User createdBy) {
        Concert concert = new Concert();
        concert.setTitle("Title");
        concert.setDescription("Description");
        concert.setCity("City");
        concert.setVenue("Venue");
        concert.setStartsAt(Instant.parse("2026-11-03T18:00:00Z"));
        concert.setStatus(status);
        concert.setCreatedBy(createdBy);
        return concert;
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
