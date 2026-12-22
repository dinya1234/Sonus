package sonus.project.service;

import org.springframework.core.io.Resource;

public interface FileStorage {

    StoredFile store(String prefix, String originalFilename, String contentType, byte[] content);

    Resource load(String key);

    void delete(String key);

    record StoredFile(
            String key,
            String originalFilename,
            String contentType,
            long sizeBytes
    ) {
    }
}
