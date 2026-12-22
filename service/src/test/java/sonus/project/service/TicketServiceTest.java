package sonus.project.service;

import sonus.project.dto.ticket.ScanTicketRequest;
import sonus.project.dto.ticket.TestTicketResponse;
import sonus.project.dto.ticket.TicketImportItem;
import sonus.project.dto.ticket.TicketImportRequest;
import sonus.project.dto.ticket.TicketImportResponse;
import sonus.project.dto.ticket.TicketScanResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.ConcertTiming;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Ticket;
import sonus.project.entity.TimingType;
import sonus.project.entity.User;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.ConcertTimingRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private ConcertTimingRepository timingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private TicketService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new TicketService(ticketRepository, timingRepository, accessService);
    }

    @Test
    void scannerMarksTicketAsUsed() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User scanner = user(actorId);
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        Ticket ticket = ticket(UUID.randomUUID());
        allowScanning(actorId, concertId, scanner);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.of(doorsOpen(Instant.now().minusSeconds(60))));
        when(ticketRepository.findForScanByQrCode(concertId, "QR-1")).thenReturn(Optional.of(ticket));

        TicketScanResponse response = service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("QR-1")
        );

        assertThat(response.used()).isTrue();
        assertThat(response.usedAt()).isNotNull();
        assertThat(response.scannedBy().id()).isEqualTo(actorId);
        assertThat(ticket.isUsed()).isTrue();
        assertThat(ticket.getScannedBy()).isSameAs(scanner);
        verify(concertRepository).findForUpdate(concertId);
    }

    @Test
    void scanningIsRejectedBeforeDoorsOpen() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User scanner = user(actorId);
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        ConcertTiming doorsOpen = new ConcertTiming();
        doorsOpen.setStartsAt(Instant.now().plusSeconds(3600));
        allowScanning(actorId, concertId, scanner);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.of(doorsOpen));

        assertThatThrownBy(() -> service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("QR-1")
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("SCAN_NOT_OPEN"));

        verify(ticketRepository, never()).findForScanByQrCode(any(), any());
        verify(ticketRepository, never()).findForScanByNumber(any(), any());
    }

    @Test
    void scanningIsRejectedWhenDoorsOpenTimingIsMissing() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowScanning(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(
                concert(concertId, ConcertStatus.PUBLISHED)
        ));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("QR-1")
        )).isInstanceOfSatisfying(ConflictException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo("SCAN_NOT_OPEN");
            assertThat(exception.getMessage()).contains("не задано");
        });

        verify(ticketRepository, never()).findForScanByQrCode(any(), any());
        verify(ticketRepository, never()).findForScanByNumber(any(), any());
    }

    @Test
    void scanningIsRejectedForDraftConcert() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.DRAFT);
        allowScanning(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));

        assertThatThrownBy(() -> service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("QR-1")
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("CONCERT_NOT_ACTIVE"));
    }

    @Test
    void alreadyUsedTicketIsRejected() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        Ticket ticket = ticket(UUID.randomUUID());
        ticket.setUsed(true);
        allowScanning(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.of(doorsOpen(Instant.now().minusSeconds(60))));
        when(ticketRepository.findForScanByQrCode(concertId, "QR-1")).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("QR-1")
        )).isInstanceOfSatisfying(ConflictException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("TICKET_ALREADY_USED"));
    }

    @Test
    void unknownTicketIsReportedAsNotFound() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        allowScanning(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.of(doorsOpen(Instant.now().minusSeconds(60))));
        when(ticketRepository.findForScanByQrCode(concertId, "missing")).thenReturn(Optional.empty());
        when(ticketRepository.findForScanByNumber(concertId, "missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.scan(
                actorId,
                concertId,
                new ScanTicketRequest("missing")
        )).isInstanceOfSatisfying(NotFoundException.class, exception ->
                assertThat(exception.getCode()).isEqualTo("TICKET_NOT_FOUND"));
    }

    @Test
    void importSkipsDuplicatesInsideRequestAndInDatabase() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        User manager = user(actorId);
        allowManager(actorId, concertId, manager);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));

        Ticket existing = ticket(UUID.randomUUID());
        existing.setNumber("A");
        existing.setQrCode("QR-A");
        when(ticketRepository.findByConcertIdAndNumberIn(eq(concertId), any()))
                .thenReturn(List.of(existing));
        when(ticketRepository.findByConcertIdAndQrCodeIn(eq(concertId), any()))
                .thenReturn(List.of());

        TicketImportRequest request = new TicketImportRequest(List.of(
                new TicketImportItem("A", "QR-NEW"),
                new TicketImportItem("B", "QR-B"),
                new TicketImportItem("B", "QR-C"),
                new TicketImportItem("C", "QR-B")
        ));

        TicketImportResponse response = service.importTickets(actorId, concertId, request);

        ArgumentCaptor<List<Ticket>> captor = ArgumentCaptor.forClass(List.class);
        verify(ticketRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getNumber()).isEqualTo("B");
        assertThat(captor.getValue().get(0).getQrCode()).isEqualTo("QR-B");
        assertThat(response.imported()).isEqualTo(1);
        assertThat(response.skipped()).isEqualTo(3);
    }

    @Test
    void scanPrefersQrCodeWhenCodeCollidesWithAnotherTicketNumber() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.PUBLISHED);
        UUID qrTicketId = UUID.randomUUID();
        Ticket byQrCode = ticket(qrTicketId);
        Ticket byNumber = ticket(UUID.randomUUID());
        allowScanning(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId, TimingType.DOORS_OPEN))
                .thenReturn(Optional.of(doorsOpen(Instant.now().minusSeconds(60))));
        when(ticketRepository.findForScanByQrCode(concertId, "X"))
                .thenReturn(Optional.of(byQrCode));

        TicketScanResponse response = service.scan(
                actorId, concertId, new ScanTicketRequest("X"));

        assertThat(response.ticketId()).isEqualTo(qrTicketId);
        assertThat(byNumber.isUsed()).isFalse();
        verify(ticketRepository, never()).findForScanByNumber(concertId, "X");
    }

    @Test
    void importSkipsCrossCollisionsWithinRequestAndDatabase() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManager(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId))
                .thenReturn(Optional.of(concert(concertId, ConcertStatus.PUBLISHED)));
        Ticket existing = ticket(UUID.randomUUID());
        existing.setNumber("B");
        existing.setQrCode("QR-A");
        when(ticketRepository.findByConcertIdAndNumberIn(eq(concertId), any()))
                .thenReturn(List.of(existing));
        when(ticketRepository.findByConcertIdAndQrCodeIn(eq(concertId), any()))
                .thenReturn(List.of());

        TicketImportResponse response = service.importTickets(actorId, concertId,
                new TicketImportRequest(List.of(
                        new TicketImportItem("A", "B"),
                        new TicketImportItem("C", "QR-C"),
                        new TicketImportItem("D", "D"),
                        new TicketImportItem("QR-C", "QR-D")
                )));

        ArgumentCaptor<List<Ticket>> captor = ArgumentCaptor.forClass(List.class);
        verify(ticketRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().getFirst().getNumber()).isEqualTo("C");
        assertThat(response.imported()).isEqualTo(1);
        assertThat(response.skipped()).isEqualTo(3);
        verify(ticketRepository).lockImport("ticket-import:" + concertId);
    }

    @Test
    void importRejectsOversizedBatch() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManager(actorId, concertId, user(actorId));
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(concert(
                concertId,
                ConcertStatus.PUBLISHED
        )));
        List<TicketImportItem> items = java.util.stream.IntStream.range(0, 5001)
                .mapToObj(index -> new TicketImportItem("N" + index, "QR" + index))
                .toList();

        assertThatThrownBy(() -> service.importTickets(
                actorId,
                concertId,
                new TicketImportRequest(items)
        )).hasMessageContaining("5000");

        verify(ticketRepository, never()).saveAll(any());
    }

    @Test
    void createTestTicketPublishesConcertAndOpensDoors() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.DRAFT);
        allowManager(actorId, concertId, user(actorId));
        when(concertRepository.findForUpdate(concertId)).thenReturn(Optional.of(concert));
        ConcertTiming futureDoors = doorsOpen(Instant.now().plusSeconds(3600));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.of(futureDoors));
        when(ticketRepository.findByConcertIdAndNumber(eq(concertId), any()))
                .thenReturn(Optional.empty());
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        TestTicketResponse response = service.createTestTicket(actorId, concertId);

        assertThat(concert.getStatus()).isEqualTo(ConcertStatus.PUBLISHED);
        assertThat(futureDoors.getStartsAt()).isBeforeOrEqualTo(Instant.now());
        assertThat(response.concertStatus()).isEqualTo("PUBLISHED");
        assertThat(response.number()).startsWith("TEST-");
        assertThat(response.qrCode()).startsWith("Sonus-TEST-");
        assertThat(response.ticketId()).isNotNull();
        verify(timingRepository).save(futureDoors);
        ArgumentCaptor<Ticket> ticketCaptor = ArgumentCaptor.forClass(Ticket.class);
        verify(ticketRepository).save(ticketCaptor.capture());
        assertThat(ticketCaptor.getValue().getConcert()).isSameAs(concert);
        assertThat(ticketCaptor.getValue().isUsed()).isFalse();
    }

    @Test
    void createTestTicketAddsDoorsOpenTimingWhenMissing() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        Concert concert = concert(concertId, ConcertStatus.DRAFT);
        allowManager(actorId, concertId, user(actorId));
        when(concertRepository.findForUpdate(concertId)).thenReturn(Optional.of(concert));
        when(timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        )).thenReturn(Optional.empty());
        when(ticketRepository.findByConcertIdAndNumber(eq(concertId), any()))
                .thenReturn(Optional.empty());
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        service.createTestTicket(actorId, concertId);

        ArgumentCaptor<ConcertTiming> timingCaptor = ArgumentCaptor.forClass(ConcertTiming.class);
        verify(timingRepository).save(timingCaptor.capture());
        ConcertTiming timing = timingCaptor.getValue();
        assertThat(timing.getType()).isEqualTo(TimingType.DOORS_OPEN);
        assertThat(timing.getConcert()).isSameAs(concert);
        assertThat(timing.getStartsAt()).isBeforeOrEqualTo(Instant.now());
    }

    private void allowScanning(UUID actorId, UUID concertId, User user) {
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

    private void allowManager(UUID actorId, UUID concertId, User user) {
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

    private Concert concert(UUID id, ConcertStatus status) {
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", id);
        concert.setStatus(status);
        return concert;
    }

    private ConcertTiming doorsOpen(Instant startsAt) {
        ConcertTiming timing = new ConcertTiming();
        timing.setType(TimingType.DOORS_OPEN);
        timing.setStartsAt(startsAt);
        return timing;
    }

    private Ticket ticket(UUID id) {
        Ticket ticket = new Ticket();
        ReflectionTestUtils.setField(ticket, "id", id);
        return ticket;
    }
}
