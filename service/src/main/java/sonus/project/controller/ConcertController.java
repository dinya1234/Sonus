package sonus.project.controller;

import sonus.project.dto.common.PageResponse;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ConcertService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/concerts")
public class ConcertController {

    private final ConcertService concertService;
    private final CurrentUserService currentUserService;

    public ConcertController(ConcertService concertService, CurrentUserService currentUserService) {
        this.concertService = concertService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public PageResponse<ConcertResponse> listVisible(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return concertService.listVisible(currentUserService.requireUserId(), page, size);
    }

    @GetMapping("/{concertId}")
    public ConcertResponse get(@PathVariable UUID concertId) {
        return concertService.get(currentUserService.requireUserId(), concertId);
    }
}
