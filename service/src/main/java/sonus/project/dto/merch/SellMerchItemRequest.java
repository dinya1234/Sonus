package sonus.project.dto.merch;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SellMerchItemRequest(
        @NotNull
        UUID itemId,

        @NotNull
        @Min(1)
        Integer quantity
) {
}
