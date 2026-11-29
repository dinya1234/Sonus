package gng.project.dto.ticket;

import java.util.UUID;

public record TicketImportResponse(
        UUID concertId,
        int imported,
        int skipped
) {
}
