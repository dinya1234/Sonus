package sonus.project.controller;

import sonus.project.dto.concert.ConcertPinnedInfoRequest;
import sonus.project.dto.concert.ConcertRequest;
import sonus.project.dto.concert.ConcertResponse;
import sonus.project.dto.concert.ConcertStatusRequest;
import sonus.project.dto.employment.AssignEmploymentRequest;
import sonus.project.dto.employment.EmploymentResponse;
import sonus.project.dto.employment.UpdateEmploymentRoleRequest;
import sonus.project.security.CurrentUserService;
import sonus.project.service.ConcertService;
import sonus.project.service.EmploymentService;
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
public class ManagerConcertController {

    private final ConcertService concertService;
    private final EmploymentService employmentService;
    private final CurrentUserService currentUserService;

    public ManagerConcertController(
            ConcertService concertService,
            EmploymentService employmentService,
            CurrentUserService currentUserService
    ) {
        this.concertService = concertService;
        this.employmentService = employmentService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConcertResponse create(@Valid @RequestBody ConcertRequest request) {
        return concertService.create(currentUserService.requireUserId(), request);
    }

    @PutMapping("/{concertId}")
    public ConcertResponse update(
            @PathVariable UUID concertId,
            @Valid @RequestBody ConcertRequest request
    ) {
        return concertService.update(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/{concertId}/status")
    public ConcertResponse changeStatus(
            @PathVariable UUID concertId,
            @Valid @RequestBody ConcertStatusRequest request
    ) {
        return concertService.changeStatus(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/{concertId}/pinned-info")
    public ConcertResponse updatePinnedInfo(
            @PathVariable UUID concertId,
            @Valid @RequestBody ConcertPinnedInfoRequest request
    ) {
        return concertService.updatePinnedInfo(
                currentUserService.requireUserId(),
                concertId,
                request
        );
    }

    @GetMapping("/{concertId}/staff")
    public List<EmploymentResponse> listStaff(@PathVariable UUID concertId) {
        return employmentService.listStaff(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/{concertId}/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public EmploymentResponse assign(
            @PathVariable UUID concertId,
            @Valid @RequestBody AssignEmploymentRequest request
    ) {
        return employmentService.assign(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/{concertId}/staff/{employmentId}")
    public EmploymentResponse updateRole(
            @PathVariable UUID concertId,
            @PathVariable UUID employmentId,
            @Valid @RequestBody UpdateEmploymentRoleRequest request
    ) {
        return employmentService.updateRole(
                currentUserService.requireUserId(),
                concertId,
                employmentId,
                request
        );
    }

    @DeleteMapping("/{concertId}/staff/{employmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @PathVariable UUID concertId,
            @PathVariable UUID employmentId
    ) {
        employmentService.remove(currentUserService.requireUserId(), concertId, employmentId);
    }
}
