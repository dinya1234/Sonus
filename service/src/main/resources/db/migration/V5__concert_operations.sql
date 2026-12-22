-- Этап 3: операции на концерте — сканирование, проходки, тайминг.
-- Явный тип позиции тайминга нужен, чтобы отличить открытие входа (BR-12)
-- от остальных событий и не зависеть от текста заголовка.

ALTER TABLE concert_timing
    ADD COLUMN type VARCHAR(30) NOT NULL DEFAULT 'OTHER';

-- В одном концерте может быть только одно открытие входа.
CREATE UNIQUE INDEX ux_concert_timing_doors_open
    ON concert_timing (concert_id)
    WHERE type = 'DOORS_OPEN';
