-- GNG-Service: ╨╜╨░╤З╨░╨╗╤М╨╜╨░╤П ╤Б╤Е╨╡╨╝╨░ ╨▒╨░╨╖╤Л ╨┤╨░╨╜╨╜╤Л╤Е.
-- ╨Т╤Б╨╡ ╤В╨░╨▒╨╗╨╕╤Ж╤Л ╨╕╤Б╨┐╨╛╨╗╤М╨╖╤Г╤О╤В UUID, created_at ╨╕ updated_at.

CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    phone         VARCHAR(30),
    avatar_url    VARCHAR(2048),
    is_manager    BOOLEAN      NOT NULL DEFAULT FALSE,
    is_admin      BOOLEAN      NOT NULL DEFAULT FALSE,
    is_blocked    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX ux_users_email ON users (LOWER(email));

CREATE TABLE concerts (
    id          UUID PRIMARY KEY,
    title       VARCHAR(255)  NOT NULL,
    description VARCHAR(4000),
    city        VARCHAR(120)  NOT NULL,
    venue       VARCHAR(255)  NOT NULL,
    starts_at   TIMESTAMPTZ   NOT NULL,
    status      VARCHAR(20)   NOT NULL,
    created_by  UUID          NOT NULL REFERENCES users (id),
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE INDEX ix_concerts_starts_at ON concerts (starts_at);
CREATE INDEX ix_concerts_status ON concerts (status);
CREATE INDEX ix_concerts_created_by ON concerts (created_by);

CREATE TABLE employments (
    id         UUID PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES users (id),
    concert_id UUID        NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    role       VARCHAR(30) NOT NULL,
    status     VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ux_employments_user_concert_role UNIQUE (user_id, concert_id, role)
);

CREATE INDEX ix_employments_user ON employments (user_id);
CREATE INDEX ix_employments_concert ON employments (concert_id);

CREATE TABLE tickets (
    id          UUID PRIMARY KEY,
    concert_id  UUID         NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    number      VARCHAR(100) NOT NULL,
    qr_code     VARCHAR(512) NOT NULL,
    is_used     BOOLEAN      NOT NULL DEFAULT FALSE,
    used_at     TIMESTAMPTZ,
    scanned_by  UUID         REFERENCES users (id),
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ux_tickets_number UNIQUE (number),
    CONSTRAINT ux_tickets_qr_code UNIQUE (qr_code)
);

CREATE INDEX ix_tickets_concert ON tickets (concert_id);
CREATE INDEX ix_tickets_is_used ON tickets (concert_id, is_used);

CREATE TABLE merch_items (
    id                 UUID PRIMARY KEY,
    concert_id         UUID           NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    name               VARCHAR(255)   NOT NULL,
    description        VARCHAR(2000),
    price              NUMERIC(12, 2) NOT NULL,
    available_quantity INTEGER        NOT NULL DEFAULT 0,
    image_url          VARCHAR(2048),
    created_at         TIMESTAMPTZ    NOT NULL,
    updated_at         TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_merch_items_quantity CHECK (available_quantity >= 0),
    CONSTRAINT ck_merch_items_price CHECK (price >= 0)
);

CREATE INDEX ix_merch_items_concert ON merch_items (concert_id);

CREATE TABLE merch_operations (
    id           UUID PRIMARY KEY,
    concert_id   UUID           NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    seller_id    UUID           NOT NULL REFERENCES users (id),
    total_amount NUMERIC(12, 2) NOT NULL,
    created_at   TIMESTAMPTZ    NOT NULL,
    updated_at   TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_merch_operations_total CHECK (total_amount >= 0)
);

CREATE INDEX ix_merch_operations_concert ON merch_operations (concert_id);
CREATE INDEX ix_merch_operations_seller ON merch_operations (seller_id);

CREATE TABLE merch_operation_items (
    id            UUID PRIMARY KEY,
    operation_id  UUID           NOT NULL REFERENCES merch_operations (id) ON DELETE CASCADE,
    merch_item_id UUID           NOT NULL REFERENCES merch_items (id),
    quantity      INTEGER        NOT NULL,
    unit_price    NUMERIC(12, 2) NOT NULL,
    line_total    NUMERIC(12, 2) NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_merch_operation_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_merch_operation_items_price CHECK (unit_price >= 0 AND line_total >= 0)
);

CREATE INDEX ix_merch_operation_items_operation ON merch_operation_items (operation_id);
CREATE INDEX ix_merch_operation_items_item ON merch_operation_items (merch_item_id);

CREATE TABLE riders (
    id           UUID PRIMARY KEY,
    concert_id   UUID        NOT NULL UNIQUE REFERENCES concerts (id) ON DELETE CASCADE,
    status       VARCHAR(20) NOT NULL,
    created_by   UUID        NOT NULL REFERENCES users (id),
    confirmed_by UUID        REFERENCES users (id),
    confirmed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL
);

CREATE TABLE rider_items (
    id           UUID PRIMARY KEY,
    rider_id     UUID          NOT NULL REFERENCES riders (id) ON DELETE CASCADE,
    name         VARCHAR(255)  NOT NULL,
    description  VARCHAR(2000),
    quantity     INTEGER       NOT NULL,
    unit         VARCHAR(30),
    is_purchased BOOLEAN       NOT NULL DEFAULT FALSE,
    purchased_by UUID          REFERENCES users (id),
    purchased_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ   NOT NULL,
    updated_at   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_rider_items_quantity CHECK (quantity > 0)
);

CREATE INDEX ix_rider_items_rider ON rider_items (rider_id);
CREATE INDEX ix_rider_items_purchased ON rider_items (rider_id, is_purchased);

CREATE TABLE access_lists (
    id         UUID PRIMARY KEY,
    concert_id UUID          NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    full_name  VARCHAR(255)  NOT NULL,
    phone      VARCHAR(30),
    note       VARCHAR(1000),
    is_used    BOOLEAN       NOT NULL DEFAULT FALSE,
    used_at    TIMESTAMPTZ,
    checked_by UUID          REFERENCES users (id),
    created_by UUID          NOT NULL REFERENCES users (id),
    created_at TIMESTAMPTZ   NOT NULL,
    updated_at TIMESTAMPTZ   NOT NULL
);

CREATE INDEX ix_access_lists_concert ON access_lists (concert_id);
CREATE INDEX ix_access_lists_used ON access_lists (concert_id, is_used);

CREATE TABLE concert_timing (
    id          UUID PRIMARY KEY,
    concert_id  UUID          NOT NULL REFERENCES concerts (id) ON DELETE CASCADE,
    title       VARCHAR(255)  NOT NULL,
    description VARCHAR(1000),
    starts_at   TIMESTAMPTZ   NOT NULL,
    ends_at     TIMESTAMPTZ,
    sort_order  INTEGER       NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE INDEX ix_concert_timing_concert ON concert_timing (concert_id, sort_order);

CREATE TABLE chat_rooms (
    id          UUID PRIMARY KEY,
    type        VARCHAR(20)  NOT NULL,
    title       VARCHAR(255),
    description VARCHAR(2000),
    concert_id  UUID         REFERENCES concerts (id) ON DELETE CASCADE,
    created_by  UUID         NOT NULL REFERENCES users (id),
    direct_key  VARCHAR(80)  UNIQUE,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_chat_rooms_concert ON chat_rooms (concert_id);
CREATE INDEX ix_chat_rooms_created_by ON chat_rooms (created_by);

CREATE TABLE chat_members (
    id           UUID PRIMARY KEY,
    chat_id      UUID        NOT NULL REFERENCES chat_rooms (id) ON DELETE CASCADE,
    user_id      UUID        NOT NULL REFERENCES users (id),
    last_read_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT ux_chat_members_chat_user UNIQUE (chat_id, user_id)
);

CREATE INDEX ix_chat_members_user ON chat_members (user_id);

CREATE TABLE messages (
    id         UUID PRIMARY KEY,
    chat_id    UUID         NOT NULL REFERENCES chat_rooms (id) ON DELETE CASCADE,
    sender_id  UUID         NOT NULL REFERENCES users (id),
    text       VARCHAR(8000),
    edited_at  TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_messages_chat_created ON messages (chat_id, created_at);
CREATE INDEX ix_messages_sender ON messages (sender_id);

CREATE TABLE message_attachments (
    id           UUID PRIMARY KEY,
    message_id   UUID          NOT NULL REFERENCES messages (id) ON DELETE CASCADE,
    file_key     VARCHAR(1024) NOT NULL,
    file_name    VARCHAR(255)  NOT NULL,
    content_type VARCHAR(100),
    size_bytes   BIGINT        NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    updated_at   TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_message_attachments_size CHECK (size_bytes >= 0)
);

CREATE INDEX ix_message_attachments_message ON message_attachments (message_id);

CREATE TABLE guides (
    id         UUID PRIMARY KEY,
    role       VARCHAR(30)    NOT NULL UNIQUE,
    title      VARCHAR(255)   NOT NULL,
    content    VARCHAR(20000) NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL,
    updated_at TIMESTAMPTZ    NOT NULL
);
