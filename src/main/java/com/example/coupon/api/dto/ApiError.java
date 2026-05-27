package com.example.coupon.api.dto;

import io.micronaut.serde.annotation.Serdeable;

/**
 * Uniform error body. {@code code} is a stable, machine-readable identifier (e.g.
 * {@code COUPON_EXHAUSTED}); {@code message} is a human-readable explanation.
 */
@Serdeable
public record ApiError(String code, String message) {
}
