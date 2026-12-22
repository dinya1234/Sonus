-- Push-токены устройств: у одного сотрудника может быть несколько устройств.
-- Токен уникален globally: он соответствует одной установке приложения и при
-- повторной регистрации перепривязывается к текущему пользователю.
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
