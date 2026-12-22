package sonus.project.service;

import sonus.project.config.StorageProperties;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {

    @TempDir
    private Path tempDir;

    private LocalFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalFileStorage(new StorageProperties(tempDir));
    }

    @Test
    void storeAndLoadRoundTrip() throws IOException {
        byte[] content = "avatar-bytes".getBytes(StandardCharsets.UTF_8);

        FileStorage.StoredFile stored = storage.store(
                "avatars/user-1",
                "My Photo.PNG",
                "image/png",
                content
        );

        assertThat(stored.key()).startsWith("avatars/user-1/");
        assertThat(stored.key()).endsWith(".png");
        assertThat(stored.originalFilename()).isEqualTo("My Photo.PNG");
        assertThat(stored.sizeBytes()).isEqualTo(content.length);

        Resource resource = storage.load(stored.key());
        assertThat(resource.getInputStream().readAllBytes()).isEqualTo(content);
    }

    @Test
    void emptyFileIsRejected() {
        assertThatThrownBy(() -> storage.store("chat-attachments/1", "a.txt", "text/plain", new byte[0]))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_EMPTY"));
    }

    @Test
    void traversalPrefixIsRejected() {
        assertThatThrownBy(() -> storage.store("../outside", "a.txt", "text/plain", new byte[]{1}))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_FILE_KEY"));
    }

    @Test
    void traversalKeyIsRejectedOnLoad() {
        assertThatThrownBy(() -> storage.load("../secret.txt"))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_FILE_KEY"));
    }

    @Test
    void missingFileIsReportedAsNotFound() {
        assertThatThrownBy(() -> storage.load("avatars/missing.png"))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_NOT_FOUND"));
    }

    @Test
    void deleteRemovesStoredFile() {
        FileStorage.StoredFile stored = storage.store(
                "avatars/user-2",
                "a.jpg",
                "image/jpeg",
                new byte[]{1, 2, 3}
        );

        storage.delete(stored.key());

        assertThatThrownBy(() -> storage.load(stored.key()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void filenameFromPathIsStoredWithoutDirectories() {
        FileStorage.StoredFile stored = storage.store(
                "avatars/user-3",
                "..\\..\\evil.txt",
                "text/plain",
                new byte[]{1}
        );

        assertThat(stored.originalFilename()).isEqualTo("evil.txt");
    }

    @Test
    void overlyLongOrUnsafeExtensionIsDropped() {
        FileStorage.StoredFile stored = storage.store(
                "avatars/user-4",
                "file.verylongextension",
                "application/octet-stream",
                new byte[]{1}
        );

        assertThat(stored.key()).doesNotContain(".");
    }
}
