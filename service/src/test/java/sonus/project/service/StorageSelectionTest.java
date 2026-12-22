package sonus.project.service;

import sonus.project.config.S3StorageConfig;
import sonus.project.config.S3StorageProperties;
import sonus.project.config.StorageProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.services.s3.S3Client;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class StorageSelectionTest {

    @TempDir
    private Path tempDir;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LocalFileStorage.class, S3FileStorage.class, S3StorageConfig.class)
            .withBean(StorageProperties.class, () -> new StorageProperties(tempDir))
            .withBean(S3StorageProperties.class, () -> new S3StorageProperties(
                    "http://localhost:9000", "us-east-1", "sonus", "minioadmin", "minioadmin", true
            ));

    private final ApplicationContextRunner migrationRunner = new ApplicationContextRunner()
            .withUserConfiguration(LocalToS3MigrationRunner.class)
            .withBean(StorageProperties.class, () -> new StorageProperties(tempDir))
            .withBean(S3StorageProperties.class, () -> new S3StorageProperties(
                    "http://localhost:9000", "us-east-1", "sonus", "minioadmin", "minioadmin", true
            ))
            .withBean(S3Client.class, () -> mock(S3Client.class));

    @Test
    void localIsDefaultAndDoesNotCreateS3Client() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(FileStorage.class);
            assertThat(context).hasSingleBean(LocalFileStorage.class);
            assertThat(context).doesNotHaveBean(S3FileStorage.class);
            assertThat(context).doesNotHaveBean(S3Client.class);
        });
    }

    @Test
    void s3ActivatesS3ClientAndDeactivatesLocalStorage() {
        runner.withPropertyValues("app.storage.type=s3").run(context -> {
            assertThat(context).hasSingleBean(FileStorage.class);
            assertThat(context).hasSingleBean(S3FileStorage.class);
            assertThat(context).doesNotHaveBean(LocalFileStorage.class);
            assertThat(context).hasSingleBean(S3Client.class);
        });
    }

    @Test
    void migrationRequiresBothMigrationFlagAndS3Storage() {
        migrationRunner.withPropertyValues("app.storage.migration.enabled=true").run(context ->
                assertThat(context).doesNotHaveBean(LocalToS3MigrationRunner.class)
        );
        migrationRunner.withPropertyValues("app.storage.type=s3").run(context ->
                assertThat(context).doesNotHaveBean(LocalToS3MigrationRunner.class)
        );
        migrationRunner.withPropertyValues(
                "app.storage.migration.enabled=true", "app.storage.type=s3"
        ).run(context -> assertThat(context).hasSingleBean(LocalToS3MigrationRunner.class));
    }
}
