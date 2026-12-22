package sonus.project.dto.timing;

import sonus.project.entity.ConcertTiming;
import sonus.project.entity.TimingType;

import java.time.Instant;
import java.util.UUID;

public record TimingResponse(
        UUID id,
        String title,
        String description,
        TimingType type,
        Instant startsAt,
        Instant endsAt,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt
) {

    public static TimingResponse from(ConcertTiming timing) {
        return new TimingResponse(
                timing.getId(),
                timing.getTitle(),
                timing.getDescription(),
                timing.getType(),
                timing.getStartsAt(),
                timing.getEndsAt(),
                timing.getSortOrder(),
                timing.getCreatedAt(),
                timing.getUpdatedAt()
        );
    }
}
