package gng.project.controller;

import gng.project.dto.merch.MerchItemResponse;
import gng.project.dto.merch.MerchOperationResponse;
import gng.project.dto.merch.MerchStatsResponse;
import gng.project.dto.merch.SellMerchRequest;
import gng.project.security.CurrentUserService;
import gng.project.service.MerchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/concerts/{concertId}/merch")
public class MerchController {

    private final MerchService merchService;
    private final CurrentUserService currentUserService;

    public MerchController(MerchService merchService, CurrentUserService currentUserService) {
        this.merchService = merchService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/items")
    public List<MerchItemResponse> items(@PathVariable UUID concertId) {
        return merchService.listItems(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/sell")
    @ResponseStatus(HttpStatus.CREATED)
    public MerchOperationResponse sell(
            @PathVariable UUID concertId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody SellMerchRequest request
    ) {
        return merchService.sell(
                currentUserService.requireUserId(),
                concertId,
                idempotencyKey,
                request
        );
    }

    @GetMapping("/operations")
    public List<MerchOperationResponse> operations(@PathVariable UUID concertId) {
        return merchService.listOperations(currentUserService.requireUserId(), concertId);
    }

    @GetMapping("/stats")
    public MerchStatsResponse stats(@PathVariable UUID concertId) {
        return merchService.stats(currentUserService.requireUserId(), concertId);
    }
}
