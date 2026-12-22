package sonus.project.service;

import sonus.project.config.StorageProperties;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

    private final Path root;

    public LocalFileStorage(StorageProperties properties) {
        this.root = properties.root().toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось создать каталог файлового хранилища: " + root,
                    exception
            );
        }
    }

    @Override
    public StoredFile store(
            String prefix,
            String originalFilename,
            String contentType,
            byte[] content
    ) {
        FileStorageKeys.requireContent(content);

        String key = FileStorageKeys.generate(prefix, originalFilename);
        Path target = resolve(key);

        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException exception) {
            throw new IllegalStateException("Не удалось сохранить файл", exception);
        }

        return new StoredFile(
                key,
                FileStorageKeys.sanitizeFileName(originalFilename),
                contentType,
                content.length
        );
    }

    @Override
    public Resource load(String key) {
        Path path = resolve(key);
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("FILE_NOT_FOUND", "Файл не найден");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException exception) {
            log.warn("Не удалось удалить файл {}: {}", key, exception.getMessage());
        }
    }

    private Path resolve(String key) {
        FileStorageKeys.validateKey(key);
        Path resolved = root.resolve(key).normalize();
        if (!resolved.startsWith(root)) {
            throw new BadRequestException("INVALID_FILE_KEY", "Некорректный ключ файла");
        }
        return resolved;
    }
}
