package sonus.project.controller;

import sonus.project.dto.common.PageResponse;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ConcertService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/concerts")
public class AdminConcertController {

    private final ConcertService concertService;
    private final CurrentUserService currentUserService;

    public AdminConcertController(ConcertService concertService, CurrentUserService currentUserService) {
        this.concertService = concertService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public PageResponse<ConcertResponse> listAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return concertService.listAll(currentUserService.requireUserId(), page, size);
    }

    @DeleteMapping("/{concertId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID concertId) {
        concertService.delete(currentUserService.requireUserId(), concertId);
    }
}
