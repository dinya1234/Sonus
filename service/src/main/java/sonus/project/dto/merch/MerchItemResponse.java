package sonus.project.dto.merch;

import sonus.project.entity.MerchItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MerchItemResponse(
        UUID id,
        String name,
        String description,
        BigDecimal price,
        int availableQuantity,
        String imageUrl,
        Instant createdAt,
        Instant updatedAt
) {

    public static MerchItemResponse from(MerchItem item) {
        return new MerchItemResponse(
                item.getId(),
                item.getName(),
                item.getDescription(),
                item.getPrice(),
                item.getAvailableQuantity(),
                item.getImageUrl(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
