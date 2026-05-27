package com.example.coupon.domain.exception;

/** The supplied coupon code does not exist. Maps to HTTP 404. */
public final class CouponNotFoundException extends CouponException {

    public static final String ERROR_CODE = "COUPON_NOT_FOUND";

    public CouponNotFoundException(String code) {
        super("Coupon '" + code + "' does not exist.");
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
