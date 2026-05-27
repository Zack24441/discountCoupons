package com.example.coupon.domain.exception;

/** A coupon with the same (case-insensitive) code already exists. Maps to HTTP 409. */
public final class DuplicateCouponCodeException extends CouponException {

    public static final String ERROR_CODE = "DUPLICATE_COUPON_CODE";

    public DuplicateCouponCodeException(String code) {
        super("A coupon with code '" + code + "' already exists.");
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
