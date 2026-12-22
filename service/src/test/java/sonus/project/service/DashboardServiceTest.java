package sonus.project.service;

import sonus.project.dto.dashboard.DashboardResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Rider;
import sonus.project.entity.RiderStatus;
import sonus.project.entity.User;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.ConcertRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.MerchItemRepository;
import sonus.project.repository.MerchOperationItemRepository;
import sonus.project.repository.MerchOperationRepository;
import sonus.project.repository.RiderItemRepository;
import sonus.project.repository.RiderRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UsageStats;
import sonus.project.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private EmploymentRepository employmentRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private AccessListEntryRepository accessListEntryRepository;

    @Mock
    private MerchItemRepository merchItemRepository;

    @Mock
    private MerchOperationRepository operationRepository;

    @Mock
    private MerchOperationItemRepository operationItemRepository;

    @Mock
    private RiderRepository riderRepository;

    @Mock
    private RiderItemRepository riderItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ConcertRepository concertRepository;

    private DashboardService service;

    @BeforeEach
    void setUp() {
        ConcertAccessService accessService = new ConcertAccessService(
                userRepository,
                concertRepository,
                employmentRepository
        );
        service = new DashboardService(
                employmentRepository,
                ticketRepository,
                accessListEntryRepository,
                merchItemRepository,
                operationRepository,
                operationItemRepository,
                riderRepository,
                riderItemRepository,
                accessService
        );
    }

    @Test
    void scannerDashboardContainsTicketsAndAccessListOnly() {
        User actor = user(false);
        Employment employment = employment(actor, ConcertRole.SCAN, EmploymentStatus.ACTIVE);
        UUID concertId = employment.getConcert().getId();
        allowActor(actor, employment);
        when(ticketRepository.usageByConcertId(concertId)).thenReturn(new UsageStats(10, 4));
        when(accessListEntryRepository.usageByConcertId(concertId)).thenReturn(new UsageStats(5, 2));

        DashboardResponse response = service.dashboard(actor.getId(), employment.getId());

        assertThat(response.role()).isEqualTo(ConcertRole.SCAN);
        assertThat(response.concert().pinnedText()).isEqualTo("Закреплённое описание");
        assertThat(response.concert().contacts()).isEqualTo("manager@example.com");
        assertThat(response.tickets().total()).isEqualTo(10);
        assertThat(response.tickets().scanned()).isEqualTo(4);
        assertThat(response.tickets().remaining()).isEqualTo(6);
        assertThat(response.accessList().total()).isEqualTo(5);
        assertThat(response.accessList().checked()).isEqualTo(2);
        assertThat(response.accessList().remaining()).isEqualTo(3);
        assertThat(response.merch()).isNull();
        assertThat(response.rider()).isNull();
        verify(ticketRepository, never()).countByConcertId(any());
        verify(accessListEntryRepository, never()).countByConcertId(any());
    }

    @Test
    void merchDashboardContainsMerchOnly() {
        User actor = user(false);
        Employment employment = employment(actor, ConcertRole.MERCH, EmploymentStatus.ACTIVE);
        UUID concertId = employment.getConcert().getId();
        allowActor(actor, employment);
        allowMerch(concertId, 3, 5, 17, 2, new BigDecimal("1250.00"));

        DashboardResponse response = service.dashboard(actor.getId(), employment.getId());

        assertThat(response.tickets()).isNull();
        assertThat(response.accessList()).isNull();
        assertThat(response.rider()).isNull();
        assertThat(response.merch()).isNotNull();
        assertThat(response.merch().itemsTotal()).isEqualTo(3);
        assertThat(response.merch().itemsSold()).isEqualTo(5);
        assertThat(response.merch().itemsRemaining()).isEqualTo(17);
        assertThat(response.merch().operationsCount()).isEqualTo(2);
        assertThat(response.merch().revenue()).isEqualByComparingTo("1250.00");
    }

    @Test
    void managerDashboardContainsAllSectionsAndRiderProgress() {
        User actor = user(false);
        Employment employment = employment(actor, ConcertRole.MANAGER, EmploymentStatus.ACTIVE);
        UUID concertId = employment.getConcert().getId();
        Rider rider = rider(concertId, RiderStatus.DRAFT);

        allowActor(actor, employment);
        when(ticketRepository.countByConcertId(concertId)).thenReturn(20L);
        when(ticketRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(20L);
        when(accessListEntryRepository.countByConcertId(concertId)).thenReturn(4L);
        when(accessListEntryRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(1L);
        allowMerch(concertId, 2, 1, 9, 1, new BigDecimal("500.00"));
        when(riderRepository.findByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(4L);
        when(riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId())).thenReturn(1L);

        DashboardResponse response = service.dashboard(actor.getId(), employment.getId());

        assertThat(response.tickets().total()).isEqualTo(20);
        assertThat(response.tickets().remaining()).isZero();
        assertThat(response.accessList().remaining()).isEqualTo(3);
        assertThat(response.merch().revenue()).isEqualByComparingTo("500.00");
        assertThat(response.rider().exists()).isTrue();
        assertThat(response.rider().status()).isEqualTo(RiderStatus.DRAFT);
        assertThat(response.rider().itemsTotal()).isEqualTo(4);
        assertThat(response.rider().itemsPurchased()).isEqualTo(1);
        assertThat(response.rider().itemsRemaining()).isEqualTo(3);
        assertThat(response.rider().editable()).isTrue();
    }

    @Test
    void managerDashboardWithoutRiderShowsEmptyEditableSection() {
        User actor = user(false);
        Employment employment = employment(actor, ConcertRole.CONCERT_ADMIN, EmploymentStatus.ACTIVE);
        UUID concertId = employment.getConcert().getId();
        allowActor(actor, employment);
        when(ticketRepository.countByConcertId(concertId)).thenReturn(0L);
        when(ticketRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(0L);
        when(accessListEntryRepository.countByConcertId(concertId)).thenReturn(0L);
        when(accessListEntryRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(0L);
        allowMerch(concertId, 0, 0, 0, 0, BigDecimal.ZERO);
        when(riderRepository.findByConcertId(concertId)).thenReturn(Optional.empty());

        DashboardResponse response = service.dashboard(actor.getId(), employment.getId());

        assertThat(response.rider().exists()).isFalse();
        assertThat(response.rider().status()).isNull();
        assertThat(response.rider().itemsTotal()).isZero();
        assertThat(response.rider().editable()).isTrue();
    }

    @Test
    void adminSeesAllSectionsEvenWithPhotographerRole() {
        User actor = user(true);
        Employment employment = employment(
                actor,
                ConcertRole.PHOTOGRAPHER,
                EmploymentStatus.ACTIVE
        );
        UUID concertId = employment.getConcert().getId();
        Rider rider = rider(concertId, RiderStatus.CONFIRMED);

        allowActor(actor, employment);
        when(ticketRepository.countByConcertId(concertId)).thenReturn(1L);
        when(ticketRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(1L);
        when(accessListEntryRepository.countByConcertId(concertId)).thenReturn(1L);
        when(accessListEntryRepository.countByConcertIdAndUsedTrue(concertId)).thenReturn(0L);
        allowMerch(concertId, 1, 0, 1, 0, BigDecimal.ZERO);
        when(riderRepository.findByConcertId(concertId)).thenReturn(Optional.of(rider));
        when(riderItemRepository.countByRiderId(rider.getId())).thenReturn(0L);
        when(riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId())).thenReturn(0L);

        DashboardResponse response = service.dashboard(actor.getId(), employment.getId());

        assertThat(response.tickets()).isNotNull();
        assertThat(response.merch()).isNotNull();
        assertThat(response.rider()).isNotNull();
        assertThat(response.rider().editable()).isFalse();
    }

    @Test
    void otherUsersEmploymentLooksMissing() {
        User actor = user(false);
        User other = user(false);
        Employment employment = employment(other, ConcertRole.SCAN, EmploymentStatus.ACTIVE);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.dashboard(actor.getId(), employment.getId()))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_FOUND"));
    }

    @Test
    void inactiveEmploymentIsForbidden() {
        User actor = user(false);
        Employment employment = employment(actor, ConcertRole.MERCH, EmploymentStatus.COMPLETED);
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));

        assertThatThrownBy(() -> service.dashboard(actor.getId(), employment.getId()))
                .isInstanceOfSatisfying(ForbiddenException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("EMPLOYMENT_NOT_ACTIVE"));
    }

    private void allowActor(User actor, Employment employment) {
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(employmentRepository.findById(employment.getId()))
                .thenReturn(Optional.of(employment));
    }

    private void allowMerch(
            UUID concertId,
            long itemsTotal,
            long itemsSold,
            long itemsRemaining,
            long operationsCount,
            BigDecimal revenue
    ) {
        when(merchItemRepository.countByConcertId(concertId)).thenReturn(itemsTotal);
        when(operationItemRepository.sumQuantityByConcertId(concertId)).thenReturn(itemsSold);
        when(merchItemRepository.sumAvailableQuantityByConcertId(concertId))
                .thenReturn(itemsRemaining);
        when(operationRepository.countByConcertId(concertId)).thenReturn(operationsCount);
        when(operationRepository.sumTotalAmountByConcertId(concertId)).thenReturn(revenue);
    }

    private User user(boolean admin) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setFirstName("Ivan");
        user.setLastName("Petrov");
        user.setAdmin(admin);
        return user;
    }

    private Employment employment(
            User user,
            ConcertRole role,
            EmploymentStatus status
    ) {
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", UUID.randomUUID());
        concert.setTitle("Концерт");
        concert.setCity("Москва");
        concert.setVenue("Площадка");
        concert.setPinnedText("Закреплённое описание");
        concert.setContacts("manager@example.com");

        Employment employment = new Employment();
        ReflectionTestUtils.setField(employment, "id", UUID.randomUUID());
        employment.setUser(user);
        employment.setConcert(concert);
        employment.setRole(role);
        employment.setStatus(status);
        return employment;
    }

    private Rider rider(UUID concertId, RiderStatus status) {
        Rider rider = new Rider();
        ReflectionTestUtils.setField(rider, "id", UUID.randomUUID());
        Concert concert = new Concert();
        ReflectionTestUtils.setField(concert, "id", concertId);
        rider.setConcert(concert);
        rider.setStatus(status);
        rider.setCreatedBy(user(false));
        return rider;
    }
}
