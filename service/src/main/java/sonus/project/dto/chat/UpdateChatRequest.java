package sonus.project.dto.chat;

import java.util.List;
import java.util.UUID;

public record UpdateChatRequest(
        String title,
        String description,
        List<UUID> participantIds
) {
}
