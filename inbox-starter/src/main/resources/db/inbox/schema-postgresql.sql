CREATE TABLE IF NOT EXISTS inbox_message (
    consumer_id VARCHAR(200) NOT NULL,
    idempotence_id VARCHAR(255) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT inbox_message_pk PRIMARY KEY (consumer_id, idempotence_id)
);
