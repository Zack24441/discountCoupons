package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/** Representation of a coupon's current state. */
@Serdeable
public record CouponResponse(
        Long id,
        String code,
        String country,
        int maxUses,
        int currentUses,
        Instant createdAt
) {
}
