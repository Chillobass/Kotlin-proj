CREATE TABLE notification_outbox
(
    id           uuid PRIMARY KEY,
    payload      bytea       NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    available_at timestamptz NOT NULL DEFAULT now(),
    attempts     integer     NOT NULL DEFAULT 0
);

CREATE INDEX ix_notification_outbox_ready ON notification_outbox (available_at, created_at, id);

CREATE TABLE notification_import
(
    source       varchar(100) PRIMARY KEY,
    last_id      uuid,
    completed    boolean NOT NULL DEFAULT false
);

INSERT INTO notification_import (source) VALUES ('monolith_notifications');
