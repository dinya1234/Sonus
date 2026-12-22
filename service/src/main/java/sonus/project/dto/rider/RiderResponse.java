package sonus.project.dto.rider;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.Rider;
import sonus.project.entity.RiderItem;
import sonus.project.entity.RiderStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RiderResponse(
        UUID id,
        UUID concertId,
        RiderStatus status,
        UserSummaryResponse createdBy,
        UserSummaryResponse confirmedBy,
        Instant confirmedAt,
        List<RiderItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {

    public static RiderResponse from(Rider rider, List<RiderItem> items) {
        return new RiderResponse(
                rider.getId(),
                rider.getConcert().getId(),
                rider.getStatus(),
                UserSummaryResponse.from(rider.getCreatedBy()),
                rider.getConfirmedBy() == null
                        ? null
                        : UserSummaryResponse.from(rider.getConfirmedBy()),
                rider.getConfirmedAt(),
                items.stream().map(RiderItemResponse::from).toList(),
                rider.getCreatedAt(),
                rider.getUpdatedAt()
        );
    }
}
