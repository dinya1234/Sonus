-- Стабильная пагинация истории сообщений: created_at может совпадать,
-- поэтому в сортировку и индекс добавлен id как tiebreaker.
DROP INDEX IF EXISTS ix_messages_chat_created;

CREATE INDEX ix_messages_chat_created_id
    ON messages (chat_id, created_at DESC, id DESC);
