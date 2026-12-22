package sonus.project.dto.document;

import com.fasterxml.jackson.annotation.JsonInclude;
import sonus.project.entity.ConcertDocument;

import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ConcertDocumentResponse(
        UUID id,
        UUID concertId,
        String kind,
        String title,
        String description,
        String content,
        String fileName,
        String contentType,
        Long sizeBytes,
        String url,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt
) {

    public static ConcertDocumentResponse from(ConcertDocument document) {
        UUID concertId = document.getConcert().getId();
        String url = document.getFileKey() == null
                ? null
                : "/api/v1/concerts/" + concertId + "/documents/" + document.getId() + "/file";
        return new ConcertDocumentResponse(
                document.getId(),
                concertId,
                document.getKind().name(),
                document.getTitle(),
                document.getDescription(),
                document.getContent(),
                document.getFileName(),
                document.getContentType(),
                document.getSizeBytes(),
                url,
                document.getSortOrder(),
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
    }
}
