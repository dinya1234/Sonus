package gng.project.dto.chat;

import gng.project.entity.ChatType;

import java.util.List;
import java.util.UUID;

public record CreateChatRequest(
        ChatType type,
        String title,
        String description,
        UUID concertId,
        UUID peerUserId,
        List<UUID> participantIds
) {
}
