package sonus.project.dto.document;

public record UpdateDocumentRequest(
        String title,
        String description,
        String content,
        Integer sortOrder
) {
}
