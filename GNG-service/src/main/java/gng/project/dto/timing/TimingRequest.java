package gng.project.dto.timing;

import gng.project.entity.TimingType;

import java.time.Instant;

public record TimingRequest(
        String title,
        String description,
        TimingType type,
        Instant startsAt,
        Instant endsAt,
        Integer sortOrder
) {
}
