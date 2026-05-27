package com.example.coupon.domain.exception;

/** The user has already redeemed this coupon (one redemption per user). Maps to HTTP 409. */
public final class CouponAlreadyRedeemedException extends CouponException {

    public static final String ERROR_CODE = "ALREADY_REDEEMED";

    public CouponAlreadyRedeemedException(String userId, String code) {
        super("User '" + userId + "' has already redeemed coupon '" + code + "'.");
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
