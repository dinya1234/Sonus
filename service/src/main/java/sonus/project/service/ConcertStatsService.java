package sonus.project.service;

import sonus.project.dto.concert.ConcertStatsResponse;
import sonus.project.entity.ConcertRole;
import sonus.project.repository.AccessListEntryRepository;
import sonus.project.repository.TicketRepository;
import sonus.project.repository.UsageStats;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ConcertStatsService {

    private final TicketRepository ticketRepository;
    private final AccessListEntryRepository accessListEntryRepository;
    private final ConcertAccessService accessService;

    public ConcertStatsService(
            TicketRepository ticketRepository,
            AccessListEntryRepository accessListEntryRepository,
            ConcertAccessService accessService
    ) {
        this.ticketRepository = ticketRepository;
        this.accessListEntryRepository = accessListEntryRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public ConcertStatsResponse scanStats(UUID actorId, UUID concertId) {
        accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.SCAN,
                ConcertRole.CONCERT_ADMIN,
                ConcertRole.MANAGER
        );
        accessService.requireConcert(concertId);
        return build(concertId);
    }

    @Transactional(readOnly = true)
    public ConcertStatsResponse concertStats(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        accessService.requireConcert(concertId);
        return build(concertId);
    }

    private ConcertStatsResponse build(UUID concertId) {
        UsageStats tickets = ticketUsage(concertId);
        UsageStats accessList = accessListUsage(concertId);
        return new ConcertStatsResponse(
                concertId,
                tickets.total(),
                tickets.used(),
                tickets.total() - tickets.used(),
                accessList.total(),
                accessList.used(),
                accessList.total() - accessList.used()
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
}
