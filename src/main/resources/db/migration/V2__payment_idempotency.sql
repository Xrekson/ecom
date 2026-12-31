ALTER TABLE payments
    ADD COLUMN idempotency_key UUID UNIQUE,
    ADD COLUMN checkout_url TEXT;

ALTER TABLE orders
    ADD COLUMN shipping_address_snapshot JSONB;

CREATE UNIQUE INDEX uq_payment_active_attempt_per_order
    ON payments(order_id)
    WHERE status IN ('INITIATED', 'PENDING');

CREATE TABLE payment_webhook_events (
    provider  VARCHAR(60) NOT NULL,
    event_id  VARCHAR(200) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (provider, event_id)
);
