package sonus.project.dto.push;

import sonus.project.entity.DevicePlatform;
import sonus.project.entity.DeviceToken;

import java.time.Instant;
import java.util.UUID;

public record DeviceTokenResponse(
        UUID id,
        DevicePlatform platform,
        String deviceId,
        String appVersion,
        Instant lastUsedAt,
        Instant createdAt
) {

    public static DeviceTokenResponse from(DeviceToken token) {
        return new DeviceTokenResponse(
                token.getId(),
                token.getPlatform(),
                token.getDeviceId(),
                token.getAppVersion(),
                token.getLastUsedAt(),
                token.getCreatedAt()
        );
    }
}
