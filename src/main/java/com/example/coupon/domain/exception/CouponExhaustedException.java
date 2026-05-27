package com.example.coupon.domain.exception;

/** The coupon has already reached its maximum number of uses. Maps to HTTP 409. */
public final class CouponExhaustedException extends CouponException {

    public static final String ERROR_CODE = "COUPON_EXHAUSTED";

    public CouponExhaustedException(String code) {
        super("Coupon '" + code + "' has reached its maximum number of uses.");
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
