package sonus.project.dto.ticket;

import java.time.Instant;
import java.util.UUID;

public record TestTicketResponse(
        UUID concertId,
        UUID ticketId,
        String number,
        String qrCode,
        String concertTitle,
        String concertStatus,
        Instant doorsOpenAt
) {
}
