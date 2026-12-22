package sonus.project.dto.merch;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SellMerchRequest(
        @NotEmpty
        List<@Valid SellMerchItemRequest> items
) {
}
