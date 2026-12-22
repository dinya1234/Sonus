package sonus.project.dto.merch;

import sonus.project.entity.MerchOperationItem;

import java.math.BigDecimal;
import java.util.UUID;

public record MerchOperationItemResponse(
        UUID itemId,
        String name,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {

    public static MerchOperationItemResponse from(MerchOperationItem item) {
        return new MerchOperationItemResponse(
                item.getMerchItem().getId(),
                item.getMerchItem().getName(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineTotal()
        );
    }
}
