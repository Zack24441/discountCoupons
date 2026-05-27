package com.example.coupon.domain;

/**
 * Outcome of a successful redemption: the coupon as it stands after the use was claimed
 * (so {@code currentUses} is up to date) together with the persisted redemption record.
 */
public record RedemptionResult(Coupon coupon, CouponRedemption redemption) {
}
