package sonus.project.controller;

import sonus.project.dto.push.DeviceTokenResponse;
import sonus.project.dto.push.RegisterDeviceTokenRequest;
import sonus.project.security.CurrentUserService;
import sonus.project.service.DeviceTokenService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users/me/device-tokens")
public class DeviceTokenController {

    private final DeviceTokenService deviceTokenService;
    private final CurrentUserService currentUserService;

    public DeviceTokenController(
            DeviceTokenService deviceTokenService,
            CurrentUserService currentUserService
    ) {
        this.deviceTokenService = deviceTokenService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.OK)
    public DeviceTokenResponse register(@Valid @RequestBody RegisterDeviceTokenRequest request) {
        return deviceTokenService.register(currentUserService.requireUserId(), request);
    }

    @GetMapping
    public List<DeviceTokenResponse> list() {
        return deviceTokenService.list(currentUserService.requireUserId());
    }

    @DeleteMapping("/{tokenId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID tokenId) {
        deviceTokenService.delete(currentUserService.requireUserId(), tokenId);
    }
}
