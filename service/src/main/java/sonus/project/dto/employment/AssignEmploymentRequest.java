package sonus.project.dto.employment;

import sonus.project.entity.ConcertRole;

import java.util.UUID;

public record AssignEmploymentRequest(
        UUID userId,
        ConcertRole role
) {
}
