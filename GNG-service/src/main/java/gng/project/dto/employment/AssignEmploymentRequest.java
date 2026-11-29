package gng.project.dto.employment;

import gng.project.entity.ConcertRole;

import java.util.UUID;

public record AssignEmploymentRequest(
        UUID userId,
        ConcertRole role
) {
}
