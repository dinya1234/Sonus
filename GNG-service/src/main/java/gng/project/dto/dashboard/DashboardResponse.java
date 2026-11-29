package gng.project.dto.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;
import gng.project.dto.concert.ConcertSummaryResponse;
import gng.project.dto.merch.MerchStatsResponse;
import gng.project.entity.ConcertRole;
import gng.project.entity.EmploymentStatus;
import gng.project.entity.RiderStatus;

import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DashboardResponse(
        UUID employmentId,
        ConcertRole role,
        EmploymentStatus status,
        ConcertSummaryResponse concert,
        Tickets tickets,
        AccessList accessList,
        MerchStatsResponse merch,
        Rider rider
) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Tickets(
            long total,
            long scanned,
            long remaining
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record AccessList(
            long total,
            long checked,
            long remaining
    ) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Rider(
            boolean exists,
            RiderStatus status,
            long itemsTotal,
            long itemsPurchased,
            long itemsRemaining,
            boolean editable
    ) {
    }
}
