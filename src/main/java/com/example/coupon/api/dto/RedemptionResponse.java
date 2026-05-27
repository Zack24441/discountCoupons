package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;

import java.time.Instant;

/** Result of a successful redemption, including the coupon's usage after the use was claimed. */
@Serdeable
public record RedemptionResponse(
        String couponCode,
        String userId,
        Instant redeemedAt,
        int currentUses,
        int maxUses,
        int remainingUses
) {
}
