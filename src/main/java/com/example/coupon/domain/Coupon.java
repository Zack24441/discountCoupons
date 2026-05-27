package com.example.coupon.domain;

import io.micronaut.data.annotation.DateCreated;
import io.micronaut.data.annotation.GeneratedValue;
import io.micronaut.data.annotation.Id;
import io.micronaut.data.annotation.MappedEntity;

import java.time.Instant;

/**
 * A discount coupon. Immutable: the usage counter is advanced through an atomic
 * conditional UPDATE in {@code CouponRepository}, never by mutating this record,
 * which keeps the increment correct under concurrency.
 *
 * <p>{@code code} is always stored upper-cased so uniqueness is case-insensitive.</p>
 */
@MappedEntity("coupon")
public record Coupon(
        @Id @GeneratedValue Long id,
        String code,
        String country,
        int maxUses,
        int currentUses,
        @DateCreated Instant createdAt
) {

    /** A brand-new coupon ready to be persisted (id and createdAt assigned by the database). */
    public static Coupon create(String normalizedCode, String country, int maxUses) {
        return new Coupon(null, normalizedCode, country, maxUses, 0, null);
    }
}
