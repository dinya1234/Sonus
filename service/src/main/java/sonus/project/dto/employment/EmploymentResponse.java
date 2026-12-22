package sonus.project.dto.employment;

import sonus.project.dto.concert.ConcertSummaryResponse;
import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.Employment;
import sonus.project.entity.EmploymentStatus;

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
