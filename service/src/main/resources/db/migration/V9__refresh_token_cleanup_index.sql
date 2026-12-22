-- Пакетная очистка истёкших refresh-токенов ищет строки по expires_at
-- без фильтра по пользователю, поэтому отдельный индекс снимает seq scan.
CREATE INDEX ix_refresh_tokens_expires ON refresh_tokens (expires_at);
