package com.example.coupon.domain;

import com.example.coupon.domain.exception.CouponAlreadyRedeemedException;
import com.example.coupon.domain.exception.CouponExhaustedException;
import com.example.coupon.domain.exception.CouponNotFoundException;
import com.example.coupon.domain.exception.CountryNotAllowedException;
import com.example.coupon.domain.exception.DuplicateCouponCodeException;
import com.example.coupon.geo.GeoProperties;
import com.example.coupon.repository.CouponRedemptionRepository;
import com.example.coupon.repository.CouponRepository;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.data.exceptions.DataAccessException;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

import java.sql.SQLException;
import java.util.Locale;

/**
 * Business logic for creating and redeeming coupons.
 *
 * <p>Correctness under concurrency rests on the database, not on application locks:
 * <ul>
 *   <li>the usage cap is enforced by an atomic conditional UPDATE
 *       ({@link CouponRepository#incrementUsageIfAvailable}) — first-come-first-served;</li>
 *   <li>code uniqueness and one-redemption-per-user are enforced by UNIQUE constraints,
 *       which also act as race-safe backstops behind the friendly pre-checks.</li>
 * </ul>
 * The caller's country is resolved <em>before</em> entering {@link #redeem} (in the web adapter),
 * so no external geolocation call is ever made while a database transaction/connection is held.</p>
 */
@Singleton
public class CouponService {

    /** PostgreSQL SQLSTATE for a unique-constraint violation. */
    private static final String UNIQUE_VIOLATION = "23505";

    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository redemptionRepository;
    private final GeoProperties geoProperties;

    public CouponService(CouponRepository couponRepository,
                         CouponRedemptionRepository redemptionRepository,
                         GeoProperties geoProperties) {
        this.couponRepository = couponRepository;
        this.redemptionRepository = redemptionRepository;
        this.geoProperties = geoProperties;
    }

    @Transactional
    public Coupon createCoupon(String rawCode, String country, int maxUses) {
        String code = normalize(rawCode);
        String normalizedCountry = normalize(country);
        if (couponRepository.existsByCode(code)) {
            throw new DuplicateCouponCodeException(rawCode);
        }
        try {
            return couponRepository.save(Coupon.create(code, normalizedCountry, maxUses));
        } catch (DataAccessException e) {
            if (isUniqueViolation(e)) {
                throw new DuplicateCouponCodeException(rawCode);
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Coupon getCoupon(String rawCode) {
        return couponRepository.findByCode(normalize(rawCode))
                .orElseThrow(() -> new CouponNotFoundException(rawCode));
    }

    /**
     * Redeems a coupon for a user. {@code callerCountry} is the ISO country code already resolved
     * from the caller's IP ({@code null} when it could not be determined).
     */
    @Transactional
    public RedemptionResult redeem(String rawCode, String userId, @Nullable String callerCountry) {
        String code = normalize(rawCode);
        Coupon coupon = couponRepository.findByCode(code)
                .orElseThrow(() -> new CouponNotFoundException(rawCode));

        verifyCountryAllowed(coupon, callerCountry);

        CouponRedemption redemption = recordRedemption(coupon, userId, code);

        if (couponRepository.incrementUsageIfAvailable(coupon.id()) == 0) {
            // Coupon is exhausted; throwing rolls back the redemption insert above.
            throw new CouponExhaustedException(code);
        }

        Coupon updated = couponRepository.findById(coupon.id()).orElse(coupon);
        return new RedemptionResult(updated, redemption);
    }

    private void verifyCountryAllowed(Coupon coupon, @Nullable String callerCountry) {
        if (callerCountry == null) {
            if (geoProperties.isRejectWhenCountryUnknown()) {
                throw CountryNotAllowedException.undetermined(coupon.country());
            }
            return;
        }
        if (!coupon.country().equalsIgnoreCase(callerCountry)) {
            throw CountryNotAllowedException.mismatch(coupon.country(), callerCountry);
        }
    }

    private CouponRedemption recordRedemption(Coupon coupon, String userId, String code) {
        if (redemptionRepository.existsByCouponIdAndUserId(coupon.id(), userId)) {
            throw new CouponAlreadyRedeemedException(userId, code);
        }
        try {
            return redemptionRepository.save(CouponRedemption.of(coupon.id(), userId));
        } catch (DataAccessException e) {
            if (isUniqueViolation(e)) {
                throw new CouponAlreadyRedeemedException(userId, code);
            }
            throw e;
        }
    }

    private static String normalize(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isUniqueViolation(DataAccessException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && UNIQUE_VIOLATION.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
