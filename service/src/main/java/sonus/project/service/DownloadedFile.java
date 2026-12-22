package sonus.project.service;

import org.springframework.core.io.Resource;

public record DownloadedFile(
        Resource resource,
        String fileName,
        String contentType,
        long sizeBytes
) {
}
