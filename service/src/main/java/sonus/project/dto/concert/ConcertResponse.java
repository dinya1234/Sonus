package sonus.project.dto.concert;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertStatus;

import java.time.Instant;
import java.util.UUID;

public record ConcertResponse(
        UUID id,
        String title,
        String description,
        String pinnedText,
        String contacts,
        String city,
        String venue,
        Instant startsAt,
        ConcertStatus status,
        UserSummaryResponse createdBy,
        Instant createdAt,
        Instant updatedAt
) {

    public static ConcertResponse from(Concert concert) {
        return new ConcertResponse(
                concert.getId(),
                concert.getTitle(),
                concert.getDescription(),
                concert.getPinnedText(),
                concert.getContacts(),
                concert.getCity(),
                concert.getVenue(),
                concert.getStartsAt(),
                concert.getStatus(),
                UserSummaryResponse.from(concert.getCreatedBy()),
                concert.getCreatedAt(),
                concert.getUpdatedAt()
        );
    }
}
