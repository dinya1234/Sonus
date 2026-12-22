package sonus.project.dto.ticket;

import sonus.project.dto.user.UserSummaryResponse;
import sonus.project.entity.Ticket;

import java.time.Instant;
import java.util.UUID;

public record TicketScanResponse(
        UUID ticketId,
        String number,
        boolean used,
        Instant usedAt,
        UserSummaryResponse scannedBy
) {

    public static TicketScanResponse from(Ticket ticket) {
        return new TicketScanResponse(
                ticket.getId(),
                ticket.getNumber(),
                ticket.isUsed(),
                ticket.getUsedAt(),
                ticket.getScannedBy() == null
                        ? null
                        : UserSummaryResponse.from(ticket.getScannedBy())
        );
    }
}
