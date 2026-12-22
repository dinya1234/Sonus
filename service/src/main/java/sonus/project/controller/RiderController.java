package sonus.project.controller;

import sonus.project.dto.rider.PurchaseRiderItemRequest;
import sonus.project.dto.rider.RiderItemRequest;
import sonus.project.dto.rider.RiderItemResponse;
import sonus.project.dto.rider.RiderResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.RiderService;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/concerts/{concertId}/rider")
public class RiderController {

    private final RiderService riderService;
    private final CurrentUserService currentUserService;

    public RiderController(RiderService riderService, CurrentUserService currentUserService) {
        this.riderService = riderService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public RiderResponse get(@PathVariable UUID concertId) {
        return riderService.get(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public RiderItemResponse addItem(
            @PathVariable UUID concertId,
            @Valid @RequestBody RiderItemRequest request
    ) {
        return riderService.addItem(
                currentUserService.requireUserId(),
                concertId,
                request
        );
    }

    @PutMapping("/items/{itemId}")
    public RiderItemResponse updateItem(
            @PathVariable UUID concertId,
            @PathVariable UUID itemId,
            @Valid @RequestBody RiderItemRequest request
    ) {
        return riderService.updateItem(
                currentUserService.requireUserId(),
                concertId,
                itemId,
                request
        );
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteItem(
            @PathVariable UUID concertId,
            @PathVariable UUID itemId
    ) {
        riderService.deleteItem(currentUserService.requireUserId(), concertId, itemId);
    }

    @PostMapping("/confirm")
    public RiderResponse confirm(@PathVariable UUID concertId) {
        return riderService.confirm(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/complete")
    public RiderResponse complete(@PathVariable UUID concertId) {
        return riderService.complete(currentUserService.requireUserId(), concertId);
    }

    @PutMapping("/items/{itemId}/purchase")
    public RiderItemResponse setPurchased(
            @PathVariable UUID concertId,
            @PathVariable UUID itemId,
            @Valid @RequestBody PurchaseRiderItemRequest request
    ) {
        return riderService.setPurchased(
                currentUserService.requireUserId(),
                concertId,
                itemId,
                request
        );
    }
}
