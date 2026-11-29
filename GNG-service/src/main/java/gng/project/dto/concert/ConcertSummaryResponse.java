package gng.project.dto.concert;

import gng.project.entity.Concert;
import gng.project.entity.ConcertStatus;

import java.time.Instant;
import java.util.UUID;

public record ConcertSummaryResponse(
        UUID id,
        String title,
        String city,
        String venue,
        Instant startsAt,
        ConcertStatus status,
        String pinnedText,
        String contacts
) {

    public static ConcertSummaryResponse from(Concert concert) {
        return new ConcertSummaryResponse(
                concert.getId(),
                concert.getTitle(),
                concert.getCity(),
                concert.getVenue(),
                concert.getStartsAt(),
                concert.getStatus(),
                concert.getPinnedText(),
                concert.getContacts()
        );
    }
}
