CREATE TABLE coupons (
    id VARCHAR(36) PRIMARY KEY,
    service_type VARCHAR(100) NOT NULL,
    discount_amount VARCHAR(50) NOT NULL,
    expiration_date DATE NOT NULL,
    recipient_name VARCHAR(120),
    recipient_email VARCHAR(160),
    uses_allowed INT,
    remaining_uses INT,
    redemption_count INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    pass_url TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_redeemed_at TIMESTAMPTZ
);

CREATE TABLE redemption_events (
    id BIGSERIAL PRIMARY KEY,
    coupon_id VARCHAR(36) NOT NULL REFERENCES coupons(id),
    idempotency_key VARCHAR(64) NOT NULL UNIQUE,
    redeemed_by VARCHAR(120) NOT NULL,
    redeemed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_coupons_status_exp ON coupons(status, expiration_date);