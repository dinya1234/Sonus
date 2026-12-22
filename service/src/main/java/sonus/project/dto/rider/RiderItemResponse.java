package sonus.project.dto.rider;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.RiderItem;

import java.time.Instant;
import java.util.UUID;

public record RiderItemResponse(
        UUID id,
        String name,
        String description,
        int quantity,
        String unit,
        boolean purchased,
        UserSummaryResponse purchasedBy,
        Instant purchasedAt,
        Instant createdAt,
        Instant updatedAt
) {

    public static RiderItemResponse from(RiderItem item) {
        return new RiderItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getQuantity(),
                item.getUnit(),
                item.isPurchased(),
                item.getPurchasedBy() == null
                        ? null
                        : UserSummaryResponse.from(item.getPurchasedBy()),
                item.getPurchasedAt(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
