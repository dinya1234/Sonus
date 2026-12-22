package sonus.project.controller;

import sonus.project.dto.merch.MerchItemRequest;
import sonus.project.dto.merch.MerchItemResponse;
import sonus.project.security.CurrentUserService;
import sonus.project.service.MerchService;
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
@RequestMapping("/api/v1/manager/concerts/{concertId}/merch")
public class ManagerMerchController {

    private final MerchService merchService;
    private final CurrentUserService currentUserService;

    public ManagerMerchController(
            MerchService merchService,
            CurrentUserService currentUserService
    ) {
        this.merchService = merchService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/items")
    public List<MerchItemResponse> items(@PathVariable UUID concertId) {
        return merchService.listForManager(currentUserService.requireUserId(), concertId);
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public MerchItemResponse create(
            @PathVariable UUID concertId,
            @Valid @RequestBody MerchItemRequest request
    ) {
        return merchService.createItem(currentUserService.requireUserId(), concertId, request);
    }

    @PutMapping("/items/{itemId}")
    public MerchItemResponse update(
            @PathVariable UUID concertId,
            @PathVariable UUID itemId,
            @Valid @RequestBody MerchItemRequest request
    ) {
        return merchService.updateItem(
                currentUserService.requireUserId(),
                concertId,
                itemId,
                request
        );
    }

    @DeleteMapping("/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID concertId,
            @PathVariable UUID itemId
    ) {
        merchService.deleteItem(currentUserService.requireUserId(), concertId, itemId);
    }
}
