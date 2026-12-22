package sonus.project.dto.concert;

import java.util.UUID;

public record ConcertStatsResponse(
        UUID concertId,
        long ticketsTotal,
        long ticketsScanned,
        long ticketsRemaining,
        long accessListTotal,
        long accessListChecked,
        long accessListRemaining
) {
}
