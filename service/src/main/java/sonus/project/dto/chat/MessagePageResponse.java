package sonus.project.dto.chat;

import java.util.List;

public record MessagePageResponse(
        List<MessageResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
}
