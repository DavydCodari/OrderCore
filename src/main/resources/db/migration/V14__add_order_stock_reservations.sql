ALTER TABLE orders ADD COLUMN expires_at TIMESTAMPTZ;

UPDATE orders SET status = 'CANCELLED' WHERE status = 'CREATED';

ALTER TABLE orders ADD CONSTRAINT ck_orders_created_have_expiry
    CHECK (status <> 'CREATED' OR expires_at IS NOT NULL);

CREATE UNIQUE INDEX ux_orders_customer_created ON orders (customer_id) WHERE status = 'CREATED';
CREATE INDEX ix_orders_reservation_expiry ON orders (expires_at, id) WHERE status = 'CREATED';
