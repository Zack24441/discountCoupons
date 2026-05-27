-- Discount coupons schema.
--
-- `code` is stored upper-cased so uniqueness is case-insensitive (WIOSNA == wiosna);
-- the application normalises before every write and lookup.
CREATE TABLE coupon (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code         VARCHAR(64)  NOT NULL,
    country      CHAR(2)      NOT NULL,           -- ISO 3166-1 alpha-2
    max_uses     INTEGER      NOT NULL CHECK (max_uses > 0),
    current_uses INTEGER      NOT NULL DEFAULT 0 CHECK (current_uses >= 0),
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT uq_coupon_code      UNIQUE (code),
    CONSTRAINT chk_uses_within_max CHECK (current_uses <= max_uses)
);

-- One redemption per (coupon, user). The unique constraint is the race-safe
-- backstop enforcing the optional "a user may redeem a coupon only once" rule.
CREATE TABLE coupon_redemption (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    coupon_id   BIGINT       NOT NULL REFERENCES coupon (id),
    user_id     VARCHAR(128) NOT NULL,
    redeemed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT uq_redemption_user UNIQUE (coupon_id, user_id)
);

CREATE INDEX idx_redemption_coupon ON coupon_redemption (coupon_id);
