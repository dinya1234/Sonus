-- Идемпотентность продажи мерча: клиент передаёт заголовок Idempotency-Key,
-- сервер сохраняет ключ и отпечаток запроса. Повтор с тем же ключом возвращает
-- ранее созданную операцию и не списывает остатки повторно.
ALTER TABLE merch_operations
    ADD COLUMN idempotency_key VARCHAR(100),
    ADD COLUMN request_hash VARCHAR(64);

ALTER TABLE merch_operations
    ADD CONSTRAINT ck_merch_operations_idempotency
    CHECK ((idempotency_key IS NULL) = (request_hash IS NULL));

-- NULL-ключи (исторические операции) не участвуют в проверке уникальности.
CREATE UNIQUE INDEX ux_merch_operations_concert_idempotency
    ON merch_operations (concert_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
