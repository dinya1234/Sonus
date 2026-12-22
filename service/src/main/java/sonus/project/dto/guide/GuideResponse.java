package sonus.project.dto.guide;

import sonus.project.entity.ConcertRole;
import sonus.project.entity.Guide;

import java.time.Instant;
import java.util.UUID;

public record GuideResponse(
        UUID id,
        ConcertRole role,
        String title,
        String content,
        Instant createdAt,
        Instant updatedAt
) {

    public static GuideResponse from(Guide guide) {
        return new GuideResponse(
                guide.getId(),
                guide.getRole(),
                guide.getTitle(),
                guide.getContent(),
                guide.getCreatedAt(),
                guide.getUpdatedAt()
        );
    }
}
