package sonus.project.dto.chat;

import sonus.project.entity.MessageAttachment;

import java.util.UUID;

public record AttachmentResponse(
        UUID id,
        String fileName,
        String contentType,
        long sizeBytes,
        String url
) {

    public static AttachmentResponse from(MessageAttachment attachment, UUID chatId) {
        return new AttachmentResponse(
                attachment.getId(),
                attachment.getFileName(),
                attachment.getContentType(),
                attachment.getSizeBytes(),
                "/api/v1/chats/" + chatId + "/attachments/" + attachment.getId()
        );
    }
}
