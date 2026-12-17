CREATE TABLE IF NOT EXISTS coupons (
    id               BIGSERIAL PRIMARY KEY,
    code             VARCHAR(40)    NOT NULL UNIQUE,
    description      VARCHAR(255),
    discount_type    VARCHAR(20)    NOT NULL,
    discount_value   NUMERIC(10, 2) NOT NULL,
    min_order_amount NUMERIC(10, 2),
    max_uses         INTEGER,
    used_count       INTEGER        NOT NULL,
    expires_at       TIMESTAMP,
    active           BOOLEAN        NOT NULL,
    created_at       TIMESTAMP
);

ALTER TABLE orders ADD COLUMN IF NOT EXISTS subtotal        NUMERIC(10, 2);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(10, 2);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS shipping_fee    NUMERIC(10, 2);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS tax_amount      NUMERIC(10, 2);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS coupon_code     VARCHAR(40);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS shipping_zone   VARCHAR(40);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS invoice_number  VARCHAR(40);

ALTER TABLE users ADD COLUMN IF NOT EXISTS preferred_currency VARCHAR(3);
