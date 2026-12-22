-- Refresh-╤В╨╛╨║╨╡╨╜╤Л ╤Е╤А╨░╨╜╤П╤В╤Б╤П ╨▓ ╨С╨Ф ╨▓ ╨▓╨╕╨┤╨╡ SHA-256-╤Е╨╡╤И╨░.
-- ╨Ю╤В╨╖╤Л╨▓ ╨▓╤Л╨┐╨╛╨╗╨╜╤П╨╡╤В╤Б╤П ╨┐╤А╨╛╤Б╤В╨░╨▓╨╗╨╡╨╜╨╕╨╡╨╝ revoked_at; ╨╕╤Б╤В╤С╨║╤И╨╕╨╡ ╨╖╨░╨┐╨╕╤Б╨╕ ╨╝╨╛╨╢╨╜╨╛ ╤Г╨┤╨░╨╗╤П╤В╤М ╨┐╨░╨║╨╡╤В╨╜╨╛.
CREATE TABLE refresh_tokens (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ux_refresh_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);
CREATE INDEX ix_refresh_tokens_active ON refresh_tokens (user_id, expires_at)
    WHERE revoked_at IS NULL;
