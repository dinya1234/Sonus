package sonus.project.dto.ticket;

import java.util.List;

public record TicketImportRequest(
        List<TicketImportItem> tickets
) {
}
