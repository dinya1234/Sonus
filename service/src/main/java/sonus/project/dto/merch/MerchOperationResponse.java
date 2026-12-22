package sonus.project.dto.merch;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.MerchOperation;
import sonus.project.entity.MerchOperationItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MerchOperationResponse(
        UUID id,
        UUID concertId,
        UserSummaryResponse seller,
        BigDecimal totalAmount,
        List<MerchOperationItemResponse> items,
        Instant createdAt
) {

    public static MerchOperationResponse from(
            MerchOperation operation,
            List<MerchOperationItem> items
    ) {
        return new MerchOperationResponse(
                operation.getId(),
                operation.getConcert().getId(),
                UserSummaryResponse.from(operation.getSeller()),
                operation.getTotalAmount(),
                items.stream().map(MerchOperationItemResponse::from).toList(),
                operation.getCreatedAt()
        );
    }
}
