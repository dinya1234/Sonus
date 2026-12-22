package sonus.project.integration;

import sonus.project.exception.NotFoundException;
import sonus.project.service.DatabaseFileStorage;
import sonus.project.service.FileStorage;
import sonus.project.support.EmbeddedPostgresDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class DatabaseFileStorageIntegrationTest {

    private static final EmbeddedPostgresDatabase DATABASE = EmbeddedPostgresDatabase.create();

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        DATABASE.register(registry);
    }

    @Autowired
    private DatabaseFileStorage storage;

    @Test
    void storesLoadsAndDeletesFileInDatabase() throws IOException {
        byte[] content = "avatar-bytes".getBytes(StandardCharsets.UTF_8);

        FileStorage.StoredFile stored = storage.store(
                "avatars/test-user",
                "avatar.png",
                "image/png",
                content
        );

        assertThat(stored.key()).startsWith("avatars/test-user/");
        assertThat(stored.key()).endsWith(".png");
        assertThat(stored.originalFilename()).isEqualTo("avatar.png");
        assertThat(stored.sizeBytes()).isEqualTo(content.length);

        Resource loaded = storage.load(stored.key());
        assertThat(loaded.getFilename()).isEqualTo("avatar.png");
        assertThat(loaded.getInputStream().readAllBytes()).isEqualTo(content);

        storage.delete(stored.key());

        assertThatThrownBy(() -> storage.load(stored.key()))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_NOT_FOUND"));
    }
}
