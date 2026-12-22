package sonus.project.service;

import sonus.project.config.S3StorageProperties;
import sonus.project.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "type", havingValue = "s3")
public class S3FileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(S3FileStorage.class);

    private final S3Client client;
    private final S3StorageProperties properties;

    public S3FileStorage(S3Client client, S3StorageProperties properties) {
        this.client = client;
        this.properties = properties;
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
        client.putObject(
                PutObjectRequest.builder()
                        .bucket(properties.bucket())
                        .key(key)
                        .contentType(contentType)
                        .contentLength((long) content.length)
                        .build(),
                RequestBody.fromBytes(content)
        );

        return new StoredFile(
                key,
                FileStorageKeys.sanitizeFileName(originalFilename),
                contentType,
                content.length
        );
    }

    @Override
    public Resource load(String key) {
        FileStorageKeys.validateKey(key);

        try {
            ResponseBytes<GetObjectResponse> object = client.getObjectAsBytes(
                    GetObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .build()
            );
            return new S3Resource(object.asByteArray(), fileNameFromKey(key));
        } catch (NoSuchKeyException exception) {
            throw new NotFoundException("FILE_NOT_FOUND", "Файл не найден");
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                throw new NotFoundException("FILE_NOT_FOUND", "Файл не найден");
            }
            throw exception;
        }
    }

    @Override
    public void delete(String key) {
        FileStorageKeys.validateKey(key);
        try {
            client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(key)
                    .build());
        } catch (S3Exception exception) {
            log.warn("Не удалось удалить объект {}: {}", key, exception.getMessage());
        }
    }

    private static String fileNameFromKey(String key) {
        return FileStorageKeys.sanitizeFileName(key.substring(key.lastIndexOf('/') + 1));
    }

    private static final class S3Resource extends ByteArrayResource {

        private final String filename;

        private S3Resource(byte[] content, String filename) {
            super(content);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}
