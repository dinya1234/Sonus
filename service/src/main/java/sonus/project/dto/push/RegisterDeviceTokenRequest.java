package sonus.project.dto.push;

import sonus.project.entity.DevicePlatform;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterDeviceTokenRequest(
        @NotNull @Size(max = 2048) String token,
        @NotNull DevicePlatform platform,
        @Size(max = 255) String deviceId,
        @Size(max = 50) String appVersion
) {
}
