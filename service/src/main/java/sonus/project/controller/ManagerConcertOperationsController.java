package sonus.project.controller;

import sonus.project.dto.accesslist.AccessListEntryRequest;
import sonus.project.dto.accesslist.AccessListEntryResponse;
import sonus.project.dto.concert.ConcertStatsResponse;
import sonus.project.dto.ticket.TestTicketResponse;
import sonus.project.dto.ticket.TicketImportRequest;
import sonus.project.dto.ticket.TicketImportResponse;
import sonus.project.dto.timing.TimingRequest;
import sonus.project.dto.timing.TimingResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.AccessListService;
import sonus.project.service.ConcertStatsService;
import sonus.project.service.ConcertTimingService;
import sonus.project.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/manager/concerts")
public class ManagerConcertOperationsController {

    private final AccessListService accessListService;
    private final ConcertTimingService timingService;
    private final TicketService ticketService;
    private final ConcertStatsService statsService;
    private final CurrentUserService currentUserService;

    public ManagerConcertOperationsController(
            AccessListService accessListService,
            ConcertTimingService timingService,
            TicketService ticketService,
            ConcertStatsService statsService,
            CurrentUserService currentUserService
    ) {
        this.accessListService = accessListService;
        this.timingService = timingService;
        this.ticketService = ticketService;
        this.statsService = statsService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/{concertId}/access-list")
    public List<AccessListEntryResponse> listAccessList(@PathVariable UUID concertId) {
        return accessListService.listForManager(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/{concertId}/access-list")
    @ResponseStatus(HttpStatus.CREATED)
    public AccessListEntryResponse createAccessListEntry(
            @PathVariable UUID concertId,
            @Valid @RequestBody AccessListEntryRequest request
    ) {
        return accessListService.create(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/{concertId}/access-list/{entryId}")
    public AccessListEntryResponse updateAccessListEntry(
            @PathVariable UUID concertId,
            @PathVariable UUID entryId,
            @Valid @RequestBody AccessListEntryRequest request
    ) {
        return accessListService.update(
                currentUserService.requireUserId(),
                concertId,
                entryId,
                request
        );
    }

    @DeleteMapping("/{concertId}/access-list/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccessListEntry(
            @PathVariable UUID concertId,
            @PathVariable UUID entryId
    ) {
        accessListService.delete(currentUserService.requireUserId(), concertId, entryId);
    }

    @GetMapping("/{concertId}/timing")
    public List<TimingResponse> listTiming(@PathVariable UUID concertId) {
        return timingService.listForManager(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/{concertId}/timing")
    @ResponseStatus(HttpStatus.CREATED)
    public TimingResponse createTiming(
            @PathVariable UUID concertId,
            @Valid @RequestBody TimingRequest request
    ) {
        return timingService.create(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/{concertId}/timing/{timingId}")
    public TimingResponse updateTiming(
            @PathVariable UUID concertId,
            @PathVariable UUID timingId,
            @Valid @RequestBody TimingRequest request
    ) {
        return timingService.update(
                currentUserService.requireUserId(),
                concertId,
                timingId,
                request
        );
    }

    @DeleteMapping("/{concertId}/timing/{timingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTiming(
            @PathVariable UUID concertId,
            @PathVariable UUID timingId
    ) {
        timingService.delete(currentUserService.requireUserId(), concertId, timingId);
    }

    @PostMapping("/{concertId}/tickets/import")
    public TicketImportResponse importTickets(
            @PathVariable UUID concertId,
            @Valid @RequestBody TicketImportRequest request
    ) {
        return ticketService.importTickets(
                currentUserService.requireUserId(),
                concertId,
                request
        );
    }

    @PostMapping("/{concertId}/tickets/test")
    @ResponseStatus(HttpStatus.CREATED)
    public TestTicketResponse createTestTicket(@PathVariable UUID concertId) {
        return ticketService.createTestTicket(currentUserService.requireUserId(), concertId);
    }

    @GetMapping("/{concertId}/stats")
    public ConcertStatsResponse stats(@PathVariable UUID concertId) {
        return statsService.concertStats(currentUserService.requireUserId(), concertId);
    }
}
