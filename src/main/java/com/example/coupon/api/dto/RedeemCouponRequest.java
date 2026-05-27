package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Payload for redeeming a coupon; the code is taken from the path. */
@Serdeable
public record RedeemCouponRequest(

        @NotBlank
        @Size(max = 128) // matches the coupon_redemption.user_id column (VARCHAR(128))
        @Pattern(regexp = "^[A-Za-z0-9_.@-]+$",
                message = "must contain only letters, digits or '-' '_' '.' '@'")
        String userId
) {
}
