package sonus.project.dto.document;

public record CreateTableDocumentRequest(
        String title,
        String description,
        String content,
        Integer sortOrder
) {
}
