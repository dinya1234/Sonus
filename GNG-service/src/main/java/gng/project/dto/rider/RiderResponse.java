package gng.project.dto.rider;

import gng.project.dto.user.UserSummaryResponse;
import gng.project.entity.Rider;
import gng.project.entity.RiderItem;
import gng.project.entity.RiderStatus;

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
