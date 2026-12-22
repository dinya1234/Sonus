package sonus.project.controller;

import sonus.project.dto.accesslist.AccessListEntryResponse;
import sonus.project.dto.concert.ConcertStatsResponse;
import sonus.project.dto.ticket.ScanTicketRequest;
import sonus.project.dto.ticket.TicketScanResponse;
import sonus.project.dto.timing.TimingResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.AccessListService;
import sonus.project.service.ConcertStatsService;
import sonus.project.service.ConcertTimingService;
import sonus.project.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/concerts/{concertId}/scan")
public class ScanController {

    private final TicketService ticketService;
    private final AccessListService accessListService;
    private final ConcertTimingService timingService;
    private final ConcertStatsService statsService;
    private final CurrentUserService currentUserService;

    public ScanController(
            TicketService ticketService,
            AccessListService accessListService,
            ConcertTimingService timingService,
            ConcertStatsService statsService,
            CurrentUserService currentUserService
    ) {
        this.ticketService = ticketService;
        this.accessListService = accessListService;
        this.timingService = timingService;
        this.statsService = statsService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/verify")
    public TicketScanResponse verify(
            @PathVariable UUID concertId,
            @Valid @RequestBody ScanTicketRequest request
    ) {
        return ticketService.scan(currentUserService.requireUserId(), concertId, request);
    }

    @GetMapping("/access-list")
    public List<AccessListEntryResponse> accessList(@PathVariable UUID concertId) {
        return accessListService.listForScanner(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/access-list/{entryId}/check")
    public AccessListEntryResponse checkAccessListEntry(
            @PathVariable UUID concertId,
            @PathVariable UUID entryId
    ) {
        return accessListService.check(
                currentUserService.requireUserId(),
                concertId,
                entryId
        );
    }

    @GetMapping("/timing")
    public List<TimingResponse> timing(@PathVariable UUID concertId) {
        return timingService.listForScanner(currentUserService.requireUserId(), concertId);
    }

    @GetMapping("/stats")
    public ConcertStatsResponse stats(@PathVariable UUID concertId) {
        return statsService.scanStats(currentUserService.requireUserId(), concertId);
    }
}
