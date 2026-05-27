package com.example.coupon.domain.exception;

/**
 * The caller's country (resolved from their IP) is not the country the coupon is restricted to,
 * or it could not be determined. Maps to HTTP 403.
 */
public final class CountryNotAllowedException extends CouponException {

    public static final String ERROR_CODE = "COUNTRY_NOT_ALLOWED";

    private CountryNotAllowedException(String message) {
        super(message);
    }

    public static CountryNotAllowedException mismatch(String required, String actual) {
        return new CountryNotAllowedException(
                "Coupon is restricted to country '" + required + "' but the request originates from '" + actual + "'.");
    }

    public static CountryNotAllowedException undetermined(String required) {
        return new CountryNotAllowedException(
                "Coupon is restricted to country '" + required + "' but the caller's country could not be determined.");
    }

    @Override
    public String errorCode() {
        return ERROR_CODE;
    }
}
