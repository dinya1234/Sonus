package sonus.project.dto.concert;

import java.time.Instant;

public record ConcertRequest(
        String title,
        String description,
        String city,
        String venue,
        Instant startsAt
) {
}
