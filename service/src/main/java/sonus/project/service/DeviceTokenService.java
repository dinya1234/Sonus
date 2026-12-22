package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.push.DeviceTokenResponse;
import sonus.project.dto.push.RegisterDeviceTokenRequest;
import sonus.project.entity.DevicePlatform;
import sonus.project.entity.DeviceToken;
import sonus.project.entity.User;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.DeviceTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class DeviceTokenService {

    private final DeviceTokenRepository deviceTokenRepository;
    private final ConcertAccessService accessService;

    public DeviceTokenService(
            DeviceTokenRepository deviceTokenRepository,
            ConcertAccessService accessService
    ) {
        this.deviceTokenRepository = deviceTokenRepository;
        this.accessService = accessService;
    }

    @Transactional
    public DeviceTokenResponse register(UUID actorId, RegisterDeviceTokenRequest request) {
        User user = accessService.requireActiveUser(actorId);
        RegisterDeviceTokenRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String token = ValidationUtils.requireText(safeRequest.token(), "Token", 2048);
        DevicePlatform platform = ValidationUtils.requireField(safeRequest.platform(), "Platform");
        String deviceId = ValidationUtils.optionalText(safeRequest.deviceId(), "DeviceId", 255);
        String appVersion = ValidationUtils.optionalText(safeRequest.appVersion(), "AppVersion", 50);

        DeviceToken deviceToken = deviceTokenRepository.findByToken(token)
                .orElseGet(DeviceToken::new);
        deviceToken.setUser(user);
        deviceToken.setToken(token);
        deviceToken.setPlatform(platform);
        deviceToken.setDeviceId(deviceId);
        deviceToken.setAppVersion(appVersion);
        deviceToken.setLastUsedAt(Instant.now());
        deviceTokenRepository.save(deviceToken);

        return DeviceTokenResponse.from(deviceToken);
    }

    @Transactional(readOnly = true)
    public List<DeviceTokenResponse> list(UUID actorId) {
        accessService.requireActiveUser(actorId);
        return deviceTokenRepository.findByUserId(actorId).stream()
                .map(DeviceTokenResponse::from)
                .sorted(Comparator.comparing(DeviceTokenResponse::id))
                .toList();
    }

    @Transactional
    public void delete(UUID actorId, UUID tokenId) {
        accessService.requireActiveUser(actorId);
        DeviceToken token = deviceTokenRepository.findByIdAndUserId(tokenId, actorId)
                .orElseThrow(() -> new NotFoundException(
                        "DEVICE_TOKEN_NOT_FOUND",
                        "Токен устройства не найден"
                ));
        deviceTokenRepository.delete(token);
    }
}
