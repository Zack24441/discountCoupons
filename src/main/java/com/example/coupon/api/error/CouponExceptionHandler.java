package com.example.coupon.api.error;

import com.example.coupon.api.dto.ApiError;
import com.example.coupon.domain.exception.CouponAlreadyRedeemedException;
import com.example.coupon.domain.exception.CouponException;
import com.example.coupon.domain.exception.CouponExhaustedException;
import com.example.coupon.domain.exception.CouponNotFoundException;
import com.example.coupon.domain.exception.CountryNotAllowedException;
import com.example.coupon.domain.exception.DuplicateCouponCodeException;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.server.exceptions.ExceptionHandler;
import jakarta.inject.Singleton;

/**
 * Translates business failures into HTTP responses with a uniform {@link ApiError} body.
 * The switch is exhaustive over the sealed {@link CouponException} hierarchy, so adding a new
 * failure type is a compile error here until it is mapped — the mapping can never silently drift.
 */
@Produces
@Singleton
public class CouponExceptionHandler implements ExceptionHandler<CouponException, HttpResponse<ApiError>> {

    @Override
    public HttpResponse<ApiError> handle(HttpRequest request, CouponException exception) {
        HttpStatus status = switch (exception) {
            case CouponNotFoundException ignored -> HttpStatus.NOT_FOUND;
            case CountryNotAllowedException ignored -> HttpStatus.FORBIDDEN;
            case DuplicateCouponCodeException ignored -> HttpStatus.CONFLICT;
            case CouponExhaustedException ignored -> HttpStatus.CONFLICT;
            case CouponAlreadyRedeemedException ignored -> HttpStatus.CONFLICT;
        };
        return HttpResponse.<ApiError>status(status)
                .body(new ApiError(exception.errorCode(), exception.getMessage()));
    }
}
