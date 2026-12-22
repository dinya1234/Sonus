package sonus.project.service;

import sonus.project.dto.concert.ConcertSummaryResponse;
import sonus.project.dto.dashboard.DashboardResponse;
import sonus.project.dto.merch.MerchStatsResponse;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;
import sonus.project.entity.Rider;
import sonus.project.entity.RiderStatus;
import sonus.project.entity.User;
import sonus.project.exception.ForbiddenException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.EmploymentRepository;
import sonus.project.repository.MerchItemRepository;
import sonus.project.repository.MerchOperationItemRepository;
import sonus.project.repository.MerchOperationRepository;
import sonus.project.repository.RiderItemRepository;
import sonus.project.repository.RiderRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UsageStats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.UUID;

@Service
public class DashboardService {

    private static final int MONEY_SCALE = 2;

    private final EmploymentRepository employmentRepository;
    private final TicketRepository ticketRepository;
    private final AccessListEntryRepository accessListEntryRepository;
    private final MerchItemRepository merchItemRepository;
    private final MerchOperationRepository operationRepository;
    private final MerchOperationItemRepository operationItemRepository;
    private final RiderRepository riderRepository;
    private final RiderItemRepository riderItemRepository;
    private final ConcertAccessService accessService;

    public DashboardService(
            EmploymentRepository employmentRepository,
            TicketRepository ticketRepository,
            AccessListEntryRepository accessListEntryRepository,
            MerchItemRepository merchItemRepository,
            MerchOperationRepository operationRepository,
            MerchOperationItemRepository operationItemRepository,
            RiderRepository riderRepository,
            RiderItemRepository riderItemRepository,
            ConcertAccessService accessService
    ) {
        this.employmentRepository = employmentRepository;
        this.ticketRepository = ticketRepository;
        this.accessListEntryRepository = accessListEntryRepository;
        this.merchItemRepository = merchItemRepository;
        this.operationRepository = operationRepository;
        this.operationItemRepository = operationItemRepository;
        this.riderRepository = riderRepository;
        this.riderItemRepository = riderItemRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard(UUID actorId, UUID employmentId) {
        User actor = accessService.requireActiveUser(actorId);
        Employment employment = requireOwnActiveEmployment(actorId, employmentId);
        UUID concertId = employment.getConcert().getId();
        ConcertRole role = employment.getRole();
        boolean admin = actor.isAdmin();

        boolean ticketsVisible = admin || role == ConcertRole.SCAN
                || role == ConcertRole.CONCERT_ADMIN
                || role == ConcertRole.MANAGER;
        boolean merchVisible = admin || role == ConcertRole.MERCH
                || role == ConcertRole.CONCERT_ADMIN
                || role == ConcertRole.MANAGER;
        boolean riderVisible = admin || role == ConcertRole.CONCERT_ADMIN
                || role == ConcertRole.MANAGER;

        return new DashboardResponse(
                employment.getId(),
                role,
                employment.getStatus(),
                ConcertSummaryResponse.from(employment.getConcert()),
                ticketsVisible ? tickets(concertId) : null,
                ticketsVisible ? accessList(concertId) : null,
                merchVisible ? merch(concertId) : null,
                riderVisible ? rider(concertId) : null
        );
    }

    private Employment requireOwnActiveEmployment(UUID actorId, UUID employmentId) {
        Employment employment = employmentRepository.findById(employmentId)
                .orElseThrow(() -> new NotFoundException(
                        "EMPLOYMENT_NOT_FOUND",
                        "Назначение не найдено"
                ));
        if (!employment.getUser().getId().equals(actorId)) {
            throw new NotFoundException("EMPLOYMENT_NOT_FOUND", "Назначение не найдено");
        }
        if (employment.getStatus() != EmploymentStatus.ACTIVE) {
            throw new ForbiddenException(
                    "EMPLOYMENT_NOT_ACTIVE",
                    "Назначение отменено или завершено"
            );
        }
        return employment;
    }

    private DashboardResponse.Tickets tickets(UUID concertId) {
        UsageStats stats = ticketUsage(concertId);
        return new DashboardResponse.Tickets(
                stats.total(), stats.used(), stats.total() - stats.used()
        );
    }

    private DashboardResponse.AccessList accessList(UUID concertId) {
        UsageStats stats = accessListUsage(concertId);
        return new DashboardResponse.AccessList(
                stats.total(), stats.used(), stats.total() - stats.used()
        );
    }

    private UsageStats ticketUsage(UUID concertId) {
        UsageStats stats = ticketRepository.usageByConcertId(concertId);
        return stats != null ? stats : new UsageStats(
                ticketRepository.countByConcertId(concertId),
                ticketRepository.countByConcertIdAndUsedTrue(concertId)
        );
    }

    private UsageStats accessListUsage(UUID concertId) {
        UsageStats stats = accessListEntryRepository.usageByConcertId(concertId);
        return stats != null ? stats : new UsageStats(
                accessListEntryRepository.countByConcertId(concertId),
                accessListEntryRepository.countByConcertIdAndUsedTrue(concertId)
        );
    }

    private MerchStatsResponse merch(UUID concertId) {
        long itemsTotal = merchItemRepository.countByConcertId(concertId);
        long itemsSold = valueOrZero(
                operationItemRepository.sumQuantityByConcertId(concertId)
        );
        long itemsRemaining = valueOrZero(
                merchItemRepository.sumAvailableQuantityByConcertId(concertId)
        );
        long operationsCount = operationRepository.countByConcertId(concertId);
        BigDecimal revenue = operationRepository.sumTotalAmountByConcertId(concertId);

        return new MerchStatsResponse(
                concertId,
                itemsTotal,
                itemsSold,
                itemsRemaining,
                operationsCount,
                revenue == null
                        ? BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                        : revenue
        );
    }

    private DashboardResponse.Rider rider(UUID concertId) {
        Optional<Rider> maybeRider = riderRepository.findByConcertId(concertId);
        if (maybeRider.isEmpty()) {
            return new DashboardResponse.Rider(false, null, 0, 0, 0, true);
        }

        Rider rider = maybeRider.get();
        long total = riderItemRepository.countByRiderId(rider.getId());
        long purchased = riderItemRepository.countByRiderIdAndPurchasedTrue(rider.getId());
        boolean editable = rider.getStatus() == RiderStatus.DRAFT;

        return new DashboardResponse.Rider(
                true,
                rider.getStatus(),
                total,
                purchased,
                total - purchased,
                editable
        );
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }
}
