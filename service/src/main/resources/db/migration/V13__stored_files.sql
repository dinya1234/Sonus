-- Резервное хранилище файлов в базе данных.
-- Используется, когда основное хранилище (S3/Supabase или локальный диск)
-- недоступно, чтобы загрузка аватаров и вложений не падала с ошибкой.
CREATE TABLE stored_files (
    file_key     VARCHAR(1024) PRIMARY KEY,
    file_name    VARCHAR(255) NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    size_bytes   BIGINT NOT NULL,
    content      BYTEA NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
