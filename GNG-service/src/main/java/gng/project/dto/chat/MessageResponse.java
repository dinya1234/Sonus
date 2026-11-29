package gng.project.dto.chat;

import gng.project.dto.user.UserSummaryResponse;
import gng.project.entity.Message;
import gng.project.entity.MessageAttachment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        UUID chatId,
        UserSummaryResponse sender,
        String text,
        List<AttachmentResponse> attachments,
        Instant editedAt,
        Instant createdAt,
        Instant updatedAt
) {

    public static MessageResponse from(Message message) {
        return from(message, List.of());
    }

    public static MessageResponse from(Message message, List<MessageAttachment> attachments) {
        UUID chatId = message.getChat().getId();
        List<AttachmentResponse> attachmentResponses = attachments.stream()
                .map(attachment -> AttachmentResponse.from(attachment, chatId))
                .toList();

        return new MessageResponse(
                message.getId(),
                chatId,
                UserSummaryResponse.from(message.getSender()),
                message.getText(),
                attachmentResponses,
                message.getEditedAt(),
                message.getCreatedAt(),
                message.getUpdatedAt()
        );
    }
}
