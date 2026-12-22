package sonus.project.service;

import sonus.project.config.S3StorageProperties;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class S3FileStorageTest {

    private static final S3StorageProperties PROPERTIES = new S3StorageProperties(
            "http://localhost:9000",
            "us-east-1",
            "sonus",
            "minioadmin",
            "minioadmin",
            true
    );

    private S3Client client;
    private S3FileStorage storage;

    @BeforeEach
    void setUp() {
        client = mock(S3Client.class);
        storage = new S3FileStorage(client, PROPERTIES);
    }

    @Test
    void storeUploadsObjectToConfiguredBucket() {
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
        byte[] content = "document-bytes".getBytes(StandardCharsets.UTF_8);

        FileStorage.StoredFile stored = storage.store(
                "concert-documents/1",
                "My Plan.PDF",
                "application/pdf",
                content
        );

        assertThat(stored.key()).startsWith("concert-documents/1/");
        assertThat(stored.key()).endsWith(".pdf");
        assertThat(stored.originalFilename()).isEqualTo("My Plan.PDF");
        assertThat(stored.sizeBytes()).isEqualTo(content.length);

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("sonus");
        assertThat(request.getValue().key()).isEqualTo(stored.key());
        assertThat(request.getValue().contentType()).isEqualTo("application/pdf");
        assertThat(request.getValue().contentLength()).isEqualTo(content.length);
    }

    @Test
    void loadReturnsResourceWithFilenameAndContent() throws IOException {
        byte[] content = "avatar-bytes".getBytes(StandardCharsets.UTF_8);
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), content));

        Resource resource = storage.load("avatars/user-1/photo.png");

        assertThat(resource.getInputStream().readAllBytes()).isEqualTo(content);
        assertThat(resource.getFilename()).isEqualTo("photo.png");

        ArgumentCaptor<GetObjectRequest> request = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(client).getObjectAsBytes(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo("sonus");
        assertThat(request.getValue().key()).isEqualTo("avatars/user-1/photo.png");
    }

    @Test
    void missingObjectIsReportedAsNotFound() {
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("missing").build());

        assertThatThrownBy(() -> storage.load("avatars/missing.png"))
                .isInstanceOfSatisfying(NotFoundException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_NOT_FOUND"));
    }

    @Test
    void s3ErrorOtherThanNotFoundIsPropagated() {
        when(client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(S3Exception.builder().statusCode(500).message("boom").build());

        assertThatThrownBy(() -> storage.load("avatars/broken.png"))
                .isInstanceOf(S3Exception.class);
    }

    @Test
    void deleteRemovesObjectFromBucket() {
        storage.delete("chat-attachments/1/file.jpg");

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(client).deleteObject(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo("sonus");
        assertThat(request.getValue().key()).isEqualTo("chat-attachments/1/file.jpg");
    }

    @Test
    void emptyFileIsRejectedWithoutCallingS3() {
        assertThatThrownBy(() -> storage.store("avatars/1", "a.txt", "text/plain", new byte[0]))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("FILE_EMPTY"));

        verify(client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void traversalKeyIsRejectedOnLoad() {
        assertThatThrownBy(() -> storage.load("../secret.txt"))
                .isInstanceOfSatisfying(BadRequestException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("INVALID_FILE_KEY"));

        verify(client, never()).getObjectAsBytes(any(GetObjectRequest.class));
    }
}
