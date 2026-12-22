-- ╨Ш╨┤╨╡╨╝╨┐╨╛╤В╨╡╨╜╤В╨╜╨╛╤Б╤В╤М ╨┐╤А╨╛╨┤╨░╨╢╨╕ ╨╝╨╡╤А╤З╨░: ╨║╨╗╨╕╨╡╨╜╤В ╨┐╨╡╤А╨╡╨┤╨░╤С╤В ╨╖╨░╨│╨╛╨╗╨╛╨▓╨╛╨║ Idempotency-Key,
-- ╤Б╨╡╤А╨▓╨╡╤А ╤Б╨╛╤Е╤А╨░╨╜╤П╨╡╤В ╨║╨╗╤О╤З ╨╕ ╨╛╤В╨┐╨╡╤З╨░╤В╨╛╨║ ╨╖╨░╨┐╤А╨╛╤Б╨░. ╨Я╨╛╨▓╤В╨╛╤А ╤Б ╤В╨╡╨╝ ╨╢╨╡ ╨║╨╗╤О╤З╨╛╨╝ ╨▓╨╛╨╖╨▓╤А╨░╤Й╨░╨╡╤В
-- ╤А╨░╨╜╨╡╨╡ ╤Б╨╛╨╖╨┤╨░╨╜╨╜╤Г╤О ╨╛╨┐╨╡╤А╨░╤Ж╨╕╤О ╨╕ ╨╜╨╡ ╤Б╨┐╨╕╤Б╤Л╨▓╨░╨╡╤В ╨╛╤Б╤В╨░╤В╨║╨╕ ╨┐╨╛╨▓╤В╨╛╤А╨╜╨╛.
ALTER TABLE merch_operations
    ADD COLUMN idempotency_key VARCHAR(100),
    ADD COLUMN request_hash VARCHAR(64);

ALTER TABLE merch_operations
    ADD CONSTRAINT ck_merch_operations_idempotency
    CHECK ((idempotency_key IS NULL) = (request_hash IS NULL));

-- NULL-╨║╨╗╤О╤З╨╕ (╨╕╤Б╤В╨╛╤А╨╕╤З╨╡╤Б╨║╨╕╨╡ ╨╛╨┐╨╡╤А╨░╤Ж╨╕╨╕) ╨╜╨╡ ╤Г╤З╨░╤Б╤В╨▓╤Г╤О╤В ╨▓ ╨┐╤А╨╛╨▓╨╡╤А╨║╨╡ ╤Г╨╜╨╕╨║╨░╨╗╤М╨╜╨╛╤Б╤В╨╕.
CREATE UNIQUE INDEX ux_merch_operations_concert_idempotency
    ON merch_operations (concert_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
