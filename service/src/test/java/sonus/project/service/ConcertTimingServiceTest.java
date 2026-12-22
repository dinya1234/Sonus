package sonus.project.service;

import sonus.project.dto.timing.TimingRequest;
import sonus.project.dto.timing.TimingResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertTiming;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.TimingType;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.ConcertTimingRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcertTimingServiceTest {

    @Mock
    private ConcertTimingRepository timingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private ConcertTimingService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new ConcertTimingService(timingRepository, accessService);
    }

    @Test
    void managerCreatesDoorsOpenEntry() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(timingRepository.existsByConcertIdAndType(concertId, TimingType.DOORS_OPEN))
                .thenReturn(false);
        when(timingRepository.save(any(ConcertTiming.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TimingResponse response = service.create(
                actorId,
                concertId,
                new TimingRequest(
                        " Открытие входа ",
                        " Главный вход ",
                        TimingType.DOORS_OPEN,
                        Instant.parse("2026-11-03T17:00:00Z"),
                        null,
                        null
                )
        );

        assertThat(response.title()).isEqualTo("Открытие входа");
        assertThat(response.description()).isEqualTo("Главный вход");
        assertThat(response.type()).isEqualTo(TimingType.DOORS_OPEN);
        assertThat(response.sortOrder()).isZero();
    }

    @Test
    void secondDoorsOpenEntryIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(timingRepository.existsByConcertIdAndType(concertId, TimingType.DOORS_OPEN))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(
                actorId,
                concertId,
                new TimingRequest(
                        "Открытие входа",
                        null,
                        TimingType.DOORS_OPEN,
                        Instant.parse("2026-11-03T17:00:00Z"),
                        null,
                        0
                )
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("TIMING_DOORS_OPEN_EXISTS"));

        verify(timingRepository, never()).save(any());
    }

    @Test
    void endBeforeStartIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.create(
                actorId,
                concertId,
                new TimingRequest(
                        "Выступление",
                        null,
                        TimingType.SHOW_START,
                        Instant.parse("2026-11-03T19:00:00Z"),
                        Instant.parse("2026-11-03T18:00:00Z"),
                        1
                )
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void missingTitleIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));

        assertThatThrownBy(() -> service.create(
                actorId,
                concertId,
                new TimingRequest(
                        " ",
                        null,
                        TimingType.OTHER,
                        Instant.parse("2026-11-03T19:00:00Z"),
                        null,
                        1
                )
        )).isInstanceOfSatisfying(BadRequestException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void updateOfUnknownEntryReturnsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID timingId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(timingRepository.findByIdAndConcertId(timingId, concertId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(
                actorId,
                concertId,
                timingId,
                new TimingRequest(
                        "Антракт",
                        null,
                        TimingType.INTERMISSION,
                        Instant.parse("2026-11-03T20:00:00Z"),
                        null,
                        2
                )
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("TIMING_NOT_FOUND"));
    }

    @Test
    void updateKeepsDoorsOpenChangingItself() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID timingId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        ConcertTiming timing = new ConcertTiming();
        ReflectionTestUtils.setField(timing, "id", timingId);
        timing.setType(TimingType.DOORS_OPEN);
        when(timingRepository.findByIdAndConcertId(timingId, concertId))
                .thenReturn(Optional.of(timing));
        when(timingRepository.existsByConcertIdAndTypeAndIdNot(
                concertId,
                TimingType.DOORS_OPEN,
                timingId
        )).thenReturn(false);

        TimingResponse response = service.update(
                actorId,
                concertId,
                timingId,
                new TimingRequest(
                        "Вход открыт",
                        null,
                        TimingType.DOORS_OPEN,
                        Instant.parse("2026-11-03T17:30:00Z"),
                        null,
                        0
                )
        );

        assertThat(response.title()).isEqualTo("Вход открыт");
        assertThat(response.type()).isEqualTo(TimingType.DOORS_OPEN);
    }

    @Test
    void deleteOfUnknownEntryReturnsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        UUID timingId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(timingRepository.findByIdAndConcertId(timingId, concertId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(actorId, concertId, timingId))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("TIMING_NOT_FOUND"));

        verify(timingRepository, never()).delete(any());
    }

    private void allowManagerOfConcert(UUID actorId, UUID concertId) {
        User manager = new User();
        ReflectionTestUtils.setField(manager, "id", actorId);
        manager.setEmail("manager@example.com");
        manager.setFirstName("Ivan");
        manager.setLastName("Petrov");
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
    }
}
