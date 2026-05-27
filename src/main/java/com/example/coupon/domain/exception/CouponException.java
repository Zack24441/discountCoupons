package com.example.coupon.domain.exception;

/**
 * Base type for business failures while redeeming a coupon. Each subtype carries a stable,
 * machine-readable {@link #errorCode()} that the API layer maps to an HTTP status and echoes
 * in the error body, so clients can branch on the outcome without parsing messages.
 */
public sealed abstract class CouponException extends RuntimeException
        permits DuplicateCouponCodeException,
                CouponNotFoundException,
                CountryNotAllowedException,
                CouponExhaustedException,
                CouponAlreadyRedeemedException {

    protected CouponException(String message) {
        super(message);
    }

    public abstract String errorCode();
}
