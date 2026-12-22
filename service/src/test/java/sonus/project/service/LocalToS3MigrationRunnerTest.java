package sonus.project.service;

import sonus.project.config.S3StorageProperties;
import sonus.project.config.StorageProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.ApplicationArguments;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocalToS3MigrationRunnerTest {

    @TempDir
    private Path tempDir;

    private S3Client client;
    private S3StorageProperties s3;
    private LocalToS3MigrationRunner runner;

    @BeforeEach
    void setUp() {
        client = mock(S3Client.class);
        s3 = new S3StorageProperties(
                "http://localhost:9000", "us-east-1", "sonus", "key", "secret", true
        );
        runner = new LocalToS3MigrationRunner(new StorageProperties(tempDir), s3, client, false);
    }

    private LocalToS3MigrationRunner deletingRunner() {
        return new LocalToS3MigrationRunner(new StorageProperties(tempDir), s3, client, true);
    }

    @Test
    void copiesFilesWithKeysRelativeToStorageRoot() throws Exception {
        Path nested = Files.createDirectories(tempDir.resolve("avatars"));
        Files.writeString(nested.resolve("user.txt"), "hello");
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build());

        runner.run(mock(ApplicationArguments.class));

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("sonus");
        assertThat(request.getValue().key()).isEqualTo("avatars/user.txt");
        assertThat(request.getValue().contentLength()).isEqualTo(5L);
    }

    @Test
    void existingObjectIsNotOverwritten() throws Exception {
        Files.createDirectories(tempDir.resolve("chat-attachments"));
        Files.writeString(tempDir.resolve("chat-attachments/file.txt"), "data");

        runner.run(mock(ApplicationArguments.class));

        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void failedUploadKeepsLocalFileEvenWhenDeletionIsEnabled() throws Exception {
        Files.createDirectories(tempDir.resolve("avatars"));
        Path file = Files.writeString(tempDir.resolve("avatars/broken.txt"), "data");
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build());
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(S3Exception.builder().statusCode(500).message("S3 недоступен").build());

        deletingRunner().run(mock(ApplicationArguments.class));

        assertThat(file).exists();
        verify(client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void uploadedFileIsDeletedOnlyAfterSuccessfulPut() throws Exception {
        Files.createDirectories(tempDir.resolve("avatars"));
        Path file = Files.writeString(tempDir.resolve("avatars/ok.txt"), "data");
        when(client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build());
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        deletingRunner().run(mock(ApplicationArguments.class));

        assertThat(file).doesNotExist();
        verify(client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void existingObjectAllowsLocalDeletionWithoutOverwrite() throws Exception {
        Files.createDirectories(tempDir.resolve("chat-attachments"));
        Path file = Files.writeString(tempDir.resolve("chat-attachments/file.txt"), "data");

        deletingRunner().run(mock(ApplicationArguments.class));

        assertThat(file).doesNotExist();
        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }
}
