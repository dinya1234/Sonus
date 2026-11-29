package gng.project.dto.employment;

import gng.project.dto.concert.ConcertSummaryResponse;
import gng.project.dto.user.UserSummaryResponse;
import gng.project.entity.ConcertRole;
import gng.project.entity.Employment;
import gng.project.entity.EmploymentStatus;

import java.time.Instant;
import java.util.UUID;

public record EmploymentResponse(
        UUID id,
        ConcertSummaryResponse concert,
        UserSummaryResponse user,
        ConcertRole role,
        EmploymentStatus status,
        Instant createdAt
) {

    public static EmploymentResponse from(Employment employment) {
        return new EmploymentResponse(
                employment.getId(),
                ConcertSummaryResponse.from(employment.getConcert()),
                UserSummaryResponse.from(employment.getUser()),
                employment.getRole(),
                employment.getStatus(),
                employment.getCreatedAt()
        );
    }
}
