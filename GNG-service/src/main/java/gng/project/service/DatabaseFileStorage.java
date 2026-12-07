package gng.project.service;

import gng.project.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Хранит файлы прямо в PostgreSQL (таблица {@code stored_files}).
 * Служит резервом, когда S3/MinIO или локальный диск недоступны.
 */
@Service
public class DatabaseFileStorage {

    private static final Logger log = LoggerFactory.getLogger(DatabaseFileStorage.class);

    private final JdbcTemplate jdbcTemplate;

    public DatabaseFileStorage(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public FileStorage.StoredFile store(
            String prefix,
            String originalFilename,
            String contentType,
            byte[] content
    ) {
        FileStorageKeys.requireContent(content);

        String key = FileStorageKeys.generate(prefix, originalFilename);
        String fileName = FileStorageKeys.sanitizeFileName(originalFilename);
        jdbcTemplate.update(
                "INSERT INTO stored_files (file_key, file_name, content_type, size_bytes, content) "
                        + "VALUES (?, ?, ?, ?, ?)",
                key,
                fileName,
                contentType,
                (long) content.length,
                content
        );

        return new FileStorage.StoredFile(key, fileName, contentType, content.length);
    }

    public Resource load(String key) {
        FileStorageKeys.validateKey(key);

        List<StoredRow> rows = jdbcTemplate.query(
                "SELECT file_name, content FROM stored_files WHERE file_key = ?",
                (resultSet, rowNum) -> new StoredRow(
                        resultSet.getString("file_name"),
                        resultSet.getBytes("content")
                ),
                key
        );
        if (rows.isEmpty()) {
            throw new NotFoundException("FILE_NOT_FOUND", "Файл не найден");
        }

        StoredRow row = rows.get(0);
        return new DatabaseResource(row.content(), row.fileName());
    }

    public void delete(String key) {
        try {
            FileStorageKeys.validateKey(key);
            jdbcTemplate.update("DELETE FROM stored_files WHERE file_key = ?", key);
        } catch (RuntimeException exception) {
            log.warn("Не удалось удалить файл {} из базы данных: {}", key, exception.getMessage());
        }
    }

    private record StoredRow(String fileName, byte[] content) {
    }

    private static final class DatabaseResource extends ByteArrayResource {

        private final String filename;

        private DatabaseResource(byte[] content, String filename) {
            super(content);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }
}
