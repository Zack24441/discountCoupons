package com.example.coupon.domain;

import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.time.Instant;

/**
 * Records that a given user redeemed a given coupon. A unique constraint on
 * {@code (coupon_id, user_id)} enforces the "one redemption per user" rule.
 */
@MappedEntity("coupon_redemption")
public record CouponRedemption(
        @Id @GeneratedValue Long id,
        Long couponId,
        String userId,
        @DateCreated Instant redeemedAt
) {

    public static CouponRedemption of(Long couponId, String userId) {
        return new CouponRedemption(null, couponId, userId, null);
    }
}
