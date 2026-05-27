package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

/** Payload for creating a coupon. Code/country are normalised (upper-cased) by the service. */
@Serdeable
public record CreateCouponRequest(

        @NotBlank
        String code,

        @NotBlank
        @Pattern(regexp = "[A-Za-z]{2}", message = "must be an ISO 3166-1 alpha-2 country code")
        String country,

        @NotNull
        @Positive
        Integer maxUses
) {
}
