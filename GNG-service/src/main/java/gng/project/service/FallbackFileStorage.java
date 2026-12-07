package gng.project.service;

import gng.project.exception.BadRequestException;
import gng.project.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

/**
 * Основное хранилище (S3 или локальный диск) с автоматическим переходом
 * на хранение в базе данных, если основное недоступно.
 */
@Service
@Primary
public class FallbackFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(FallbackFileStorage.class);

    private final FileStorage primary;
    private final DatabaseFileStorage database;

    public FallbackFileStorage(
            ObjectProvider<S3FileStorage> s3Storage,
            ObjectProvider<LocalFileStorage> localStorage,
            DatabaseFileStorage database
    ) {
        S3FileStorage s3 = s3Storage.getIfAvailable();
        LocalFileStorage local = localStorage.getIfAvailable();
        this.primary = s3 != null ? s3 : local;
        this.database = database;
        if (primary == null) {
            throw new IllegalStateException("Не настроено ни одно файловое хранилище");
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
        try {
            return primary.store(prefix, originalFilename, contentType, content);
        } catch (BadRequestException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.error(
                    "Основное файловое хранилище недоступно, сохраняем файл в базу данных: {}",
                    exception.getMessage()
            );
            return database.store(prefix, originalFilename, contentType, content);
        }
    }

    @Override
    public Resource load(String key) {
        try {
            return primary.load(key);
        } catch (NotFoundException exception) {
            return database.load(key);
        } catch (RuntimeException exception) {
            log.warn(
                    "Не удалось прочитать файл из основного хранилища, проверяем базу данных: {}",
                    exception.getMessage()
            );
            return database.load(key);
        }
    }

    @Override
    public void delete(String key) {
        try {
            primary.delete(key);
        } catch (RuntimeException exception) {
            log.warn("Не удалось удалить файл из основного хранилища: {}", exception.getMessage());
        }
        database.delete(key);
    }
}
