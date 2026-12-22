-- Билеты уникальны в рамках концерта, а не глобально: внешние системы разных
-- площадок могут выдать одинаковые номера или QR-коды. Сканирование и импорт
-- уже ограничены конкретным концертом, поэтому глобальные ограничения снимаем.
ALTER TABLE tickets DROP CONSTRAINT ux_tickets_number;
ALTER TABLE tickets DROP CONSTRAINT ux_tickets_qr_code;

ALTER TABLE tickets
    ADD CONSTRAINT ux_tickets_concert_number UNIQUE (concert_id, number);
ALTER TABLE tickets
    ADD CONSTRAINT ux_tickets_concert_qr_code UNIQUE (concert_id, qr_code);

-- Отдельный индекс по concert_id стал избыточным: составные уникальные
-- индексы выше покрывают выборки по префиксу (concert_id).
DROP INDEX ix_tickets_concert;
