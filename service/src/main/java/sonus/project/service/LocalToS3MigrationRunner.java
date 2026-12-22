package sonus.project.service;

import sonus.project.config.S3StorageProperties;
import sonus.project.config.StorageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

@Component
@Order(-100)
@ConditionalOnProperty(prefix = "app.storage.migration", name = "enabled", havingValue = "true")
@ConditionalOnProperty(prefix = "app.storage", name = "type", havingValue = "s3")
public class LocalToS3MigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalToS3MigrationRunner.class);

    private final StorageProperties storageProperties;
    private final S3StorageProperties s3Properties;
    private final S3Client s3Client;
    private final boolean deleteAfterCopy;

    public LocalToS3MigrationRunner(
            StorageProperties storageProperties,
            S3StorageProperties s3Properties,
            S3Client s3Client,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.storage.migration.delete-after-copy:false}") boolean deleteAfterCopy
    ) {
        this.storageProperties = storageProperties;
        this.s3Properties = s3Properties;
        this.s3Client = s3Client;
        this.deleteAfterCopy = deleteAfterCopy;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        Path root = storageProperties.root().toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            log.warn("Каталог {} не существует, перенос не требуется", root);
            return;
        }
        int copied = 0;
        int skipped = 0;
        int failed = 0;
        int deleted = 0;
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                String key = root.relativize(path).toString().replace('\\', '/');
                try {
                    if (exists(key)) {
                        skipped++;
                    } else {
                        byte[] content = Files.readAllBytes(path);
                        String contentType = Files.probeContentType(path);
                        s3Client.putObject(
                                PutObjectRequest.builder()
                                        .bucket(s3Properties.bucket())
                                        .key(key)
                                        .contentType(contentType)
                                        .contentLength((long) content.length)
                                        .build(),
                                RequestBody.fromBytes(content)
                        );
                        copied++;
                    }
                } catch (Exception exception) {
                                        log.warn("Не удалось перенести {} в S3, файл оставлен на диске", path, exception);
                    failed++;
                    continue;
                }
                if (deleteAfterCopy && Files.deleteIfExists(path)) {
                    deleted++;
                }
            }
        }
        log.info("Перенос файлов в S3 завершён: загружено {}, уже было {}, удалено локально {}, ошибок {}",
                copied, skipped, deleted, failed);
    }

    private boolean exists(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(s3Properties.bucket())
                    .key(key)
                    .build());
            return true;
        } catch (NoSuchKeyException exception) {
            return false;
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                return false;
            }
            throw exception;
        }
    }
}
