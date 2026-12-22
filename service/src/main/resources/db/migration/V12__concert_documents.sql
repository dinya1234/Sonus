-- ╨Ф╨╛╨║╤Г╨╝╨╡╨╜╤В╤Л ╨║╨╛╨╜╤Ж╨╡╤А╤В╨░: ╨╖╨░╨│╤А╤Г╨╢╨╡╨╜╨╜╤Л╨╣ ╤Д╨░╨╣╨╗ (FILE) ╨╕╨╗╨╕ ╤В╨░╨▒╨╗╨╕╤З╨╜╨░╤П ╨╖╨░╨┐╨╕╤Б╤М (TABLE).
-- ╨д╨░╨╣╨╗ ╤Е╤А╨░╨╜╨╕╤В╤Б╤П ╨▓╨╛ ╨▓╨╜╤Г╤В╤А╨╡╨╜╨╜╨╡╨╝ ╤Е╤А╨░╨╜╨╕╨╗╨╕╤Й╨╡, ╨▓ ╨С╨Ф тАФ ╤В╨╛╨╗╤М╨║╨╛ ╨║╨╗╤О╤З ╨╕ ╨╝╨╡╤В╨░╨┤╨░╨╜╨╜╤Л╨╡.
CREATE TABLE concert_documents (
    id           UUID PRIMARY KEY,
    concert_id   UUID          NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    kind         VARCHAR(16)   NOT NULL,
    title        VARCHAR(255)  NOT NULL,
    description  VARCHAR(1000),
    -- ╨Ч╨░╨┐╨╛╨╗╨╜╨╡╨╜╨╛ ╤В╨╛╨╗╤М╨║╨╛ ╨┤╨╗╤П FILE.
    file_key     VARCHAR(1024),
    file_name    VARCHAR(255),
    content_type VARCHAR(100),
    size_bytes   BIGINT,
    -- ╨Ч╨░╨┐╨╛╨╗╨╜╨╡╨╜╨╛ ╤В╨╛╨╗╤М╨║╨╛ ╨┤╨╗╤П TABLE: ╤В╨╡╨║╤Б╤В ╤В╨░╨▒╨╗╨╕╤Ж╤Л (CSV, JSON ╨╕╨╗╨╕ ╤А╨░╨╖╨╝╨╡╤В╨║╨░).
    content      VARCHAR(20000),
    sort_order   INTEGER       NOT NULL DEFAULT 0,
    created_by   UUID          NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ   NOT NULL,
    updated_at   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_concert_documents_kind CHECK (kind IN ('FILE', 'TABLE')),
    CONSTRAINT ck_concert_documents_file_fields CHECK (
        (kind = 'FILE' AND file_key IS NOT NULL AND file_name IS NOT NULL
         AND content_type IS NOT NULL AND size_bytes IS NOT NULL AND content IS NULL)
        OR (kind = 'TABLE' AND content IS NOT NULL
            AND file_key IS NULL AND file_name IS NULL
            AND content_type IS NULL AND size_bytes IS NULL)
    ),
    CONSTRAINT ck_concert_documents_size CHECK (size_bytes IS NULL OR size_bytes >= 0)
);

CREATE INDEX ix_concert_documents_concert ON concert_documents (concert_id, sort_order, id);
CREATE INDEX ix_concert_documents_created_by ON concert_documents (created_by);
