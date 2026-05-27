package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;

/** Payload for redeeming a coupon; the code is taken from the path. */
@Serdeable
public record RedeemCouponRequest(

        @NotBlank
        String userId
) {
}
