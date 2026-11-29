package gng.project.dto.push;

import gng.project.entity.DevicePlatform;
import gng.project.entity.DeviceToken;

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
