package sonus.project.dto.merch;

import java.math.BigDecimal;
import java.util.UUID;

public record MerchStatsResponse(
        UUID concertId,
        long itemsTotal,
        long itemsSold,
        long itemsRemaining,
        long operationsCount,
        BigDecimal revenue
) {
}
