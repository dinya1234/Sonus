package sonus.project.service;

import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FallbackFileStorageTest {

    private static final byte[] CONTENT = "avatar-bytes".getBytes(StandardCharsets.UTF_8);

    private S3FileStorage primary;
    private DatabaseFileStorage database;
    private FallbackFileStorage storage;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        primary = mock(S3FileStorage.class);
        database = mock(DatabaseFileStorage.class);
        ObjectProvider<S3FileStorage> s3Provider = mock(ObjectProvider.class);
        ObjectProvider<LocalFileStorage> localProvider = mock(ObjectProvider.class);
        when(s3Provider.getIfAvailable()).thenReturn(primary);
        when(localProvider.getIfAvailable()).thenReturn(null);
        storage = new FallbackFileStorage(s3Provider, localProvider, database);
    }

    @Test
    void storeUsesPrimaryStorageWhenItWorks() {
        FileStorage.StoredFile stored = new FileStorage.StoredFile(
                "avatars/1/photo.png", "photo.png", "image/png", CONTENT.length
        );
        when(primary.store("avatars/1", "photo.png", "image/png", CONTENT)).thenReturn(stored);

        FileStorage.StoredFile result = storage.store("avatars/1", "photo.png", "image/png", CONTENT);

        assertThat(result).isEqualTo(stored);
        verify(database, never()).store(anyString(), anyString(), anyString(), any());
    }

    @Test
    void storeFallsBackToDatabaseWhenPrimaryFails() {
        when(primary.store(anyString(), anyString(), anyString(), any()))
                .thenThrow(new IllegalStateException("S3 is down"));
        FileStorage.StoredFile stored = new FileStorage.StoredFile(
                "avatars/1/photo.png", "photo.png", "image/png", CONTENT.length
        );
        when(database.store("avatars/1", "photo.png", "image/png", CONTENT)).thenReturn(stored);

        FileStorage.StoredFile result = storage.store("avatars/1", "photo.png", "image/png", CONTENT);

        assertThat(result).isEqualTo(stored);
    }

    @Test
    void storeDoesNotFallBackOnBadRequest() {
        when(primary.store(anyString(), anyString(), anyString(), any()))
                .thenThrow(new BadRequestException("FILE_EMPTY", "Файл пустой"));

        assertThatThrownBy(() -> storage.store("avatars/1", "photo.png", "image/png", CONTENT))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_EMPTY"));

        verify(database, never()).store(anyString(), anyString(), anyString(), any());
    }

    @Test
    void loadFallsBackToDatabaseWhenObjectMissing() {
        Resource resource = new ByteArrayResource(CONTENT);
        when(primary.load("avatars/missing.png"))
                .thenThrow(new NotFoundException("FILE_NOT_FOUND", "Файл не найден"));
        when(database.load("avatars/missing.png")).thenReturn(resource);

        assertThat(storage.load("avatars/missing.png")).isSameAs(resource);
    }

    @Test
    void loadFallsBackToDatabaseWhenPrimaryFails() {
        Resource resource = new ByteArrayResource(CONTENT);
        when(primary.load("avatars/1/photo.png"))
                .thenThrow(new IllegalStateException("S3 is down"));
        when(database.load("avatars/1/photo.png")).thenReturn(resource);

        assertThat(storage.load("avatars/1/photo.png")).isSameAs(resource);
    }

    @Test
    void deleteRemovesFromBothStorages() {
        storage.delete("avatars/1/photo.png");

        verify(primary).delete(eq("avatars/1/photo.png"));
        verify(database).delete("avatars/1/photo.png");
    }
}
