-- Push-╤В╨╛╨║╨╡╨╜╤Л ╤Г╤Б╤В╤А╨╛╨╣╤Б╤В╨▓: ╤Г ╨╛╨┤╨╜╨╛╨│╨╛ ╤Б╨╛╤В╤А╤Г╨┤╨╜╨╕╨║╨░ ╨╝╨╛╨╢╨╡╤В ╨▒╤Л╤В╤М ╨╜╨╡╤Б╨║╨╛╨╗╤М╨║╨╛ ╤Г╤Б╤В╤А╨╛╨╣╤Б╤В╨▓.
-- ╨в╨╛╨║╨╡╨╜ ╤Г╨╜╨╕╨║╨░╨╗╨╡╨╜ globally: ╨╛╨╜ ╤Б╨╛╨╛╤В╨▓╨╡╤В╤Б╤В╨▓╤Г╨╡╤В ╨╛╨┤╨╜╨╛╨╣ ╤Г╤Б╤В╨░╨╜╨╛╨▓╨║╨╡ ╨┐╤А╨╕╨╗╨╛╨╢╨╡╨╜╨╕╤П ╨╕ ╨┐╤А╨╕
-- ╨┐╨╛╨▓╤В╨╛╤А╨╜╨╛╨╣ ╤А╨╡╨│╨╕╤Б╤В╤А╨░╤Ж╨╕╨╕ ╨┐╨╡╤А╨╡╨┐╤А╨╕╨▓╤П╨╖╤Л╨▓╨░╨╡╤В╤Б╤П ╨║ ╤В╨╡╨║╤Г╤Й╨╡╨╝╤Г ╨┐╨╛╨╗╤М╨╖╨╛╨▓╨░╤В╨╡╨╗╤О.
CREATE TABLE device_tokens (
    id           UUID PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token        VARCHAR(2048) NOT NULL,
    platform     VARCHAR(16)  NOT NULL,
    device_id    VARCHAR(255),
    app_version  VARCHAR(50),
    last_used_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ux_device_tokens_token UNIQUE (token)
);

CREATE INDEX ix_device_tokens_user ON device_tokens (user_id);
