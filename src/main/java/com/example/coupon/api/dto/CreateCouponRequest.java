package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Payload for creating a coupon. Code/country are normalised (upper-cased) by the service. */
@Serdeable
public record CreateCouponRequest(

        @NotBlank
        @Size(min = 3, max = 64) // upper bound matches the coupon.code column (VARCHAR(64))
        @Pattern(regexp = "^[A-Za-z0-9_-]+$",
                message = "must contain only letters, digits, hyphens or underscores")
        String code,

        @NotBlank
        @Pattern(regexp = "[A-Za-z]{2}", message = "must be an ISO 3166-1 alpha-2 country code")
        String country,

        @NotNull
        @Positive
        @Max(value = 1_000_000, message = "must not exceed 1000000")
        Integer maxUses
) {
}
