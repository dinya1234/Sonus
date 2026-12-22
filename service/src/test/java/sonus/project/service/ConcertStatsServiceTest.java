package sonus.project.service;

import sonus.project.dto.concert.ConcertStatsResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.User;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UsageStats;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcertStatsServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private AccessListEntryRepository accessListEntryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    @Mock
    private EmploymentRepository employmentRepository;

    private ConcertStatsService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new ConcertStatsService(
                ticketRepository,
                accessListEntryRepository,
                accessService
        );
    }

    @Test
    void managerStatsContainTicketsAndAccessList() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        allowManagerOfConcert(actorId, concertId);
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(ticketRepository.usageByConcertId(concertId)).thenReturn(new UsageStats(100, 40));
        when(accessListEntryRepository.usageByConcertId(concertId)).thenReturn(new UsageStats(10, 3));

        ConcertStatsResponse response = service.concertStats(actorId, concertId);

        assertThat(response.concertId()).isEqualTo(concertId);
        assertThat(response.ticketsTotal()).isEqualTo(100);
        assertThat(response.ticketsScanned()).isEqualTo(40);
        assertThat(response.ticketsRemaining()).isEqualTo(60);
        assertThat(response.accessListTotal()).isEqualTo(10);
        assertThat(response.accessListChecked()).isEqualTo(3);
        assertThat(response.accessListRemaining()).isEqualTo(7);
        verify(ticketRepository, never()).countByConcertId(any());
        verify(accessListEntryRepository, never()).countByConcertId(any());
    }

    @Test
    void scannerStatsUseScannerRoles() {
        UUID actorId = UUID.randomUUID();
        UUID concertId = UUID.randomUUID();
        User scanner = new User();
        ReflectionTestUtils.setField(scanner, "id", actorId);
        scanner.setEmail("scan@example.com");
        scanner.setFirstName("Ivan");
        scanner.setLastName("Petrov");
        when(userRepository.findById(actorId)).thenReturn(Optional.of(scanner));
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
        when(concertRepository.findById(concertId)).thenReturn(Optional.of(new Concert()));
        when(ticketRepository.countByConcertId(concertId)).thenReturn(5L);
        when(ticketRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(5L);
        when(accessListEntryRepository.countByConcertId(concertId)).thenReturn(0L);
        when(accessListEntryRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(0L);

        ConcertStatsResponse response = service.scanStats(actorId, concertId);

        assertThat(response.ticketsRemaining()).isZero();
        assertThat(response.accessListRemaining()).isZero();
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
