package com.example.coupon.api;

import com.example.coupon.api.dto.CouponResponse;
import com.example.coupon.api.dto.CreateCouponRequest;
import com.example.coupon.api.dto.RedeemCouponRequest;
import com.example.coupon.api.dto.RedemptionResponse;
import com.example.coupon.domain.Coupon;
import com.example.coupon.domain.CouponService;
import com.example.coupon.domain.RedemptionResult;
import com.example.coupon.geo.ClientIpResolver;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Post;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import jakarta.validation.Valid;

import java.net.URI;

/**
 * Coupon REST API. Runs on the blocking executor because the handlers perform blocking
 * JDBC/transactional work and must not occupy the Netty event loop.
 */
@Controller("/api/coupons")
@ExecuteOn(TaskExecutors.BLOCKING)
public class CouponController {

    private final CouponService couponService;
    private final CouponMapper couponMapper;
    private final ClientIpResolver clientIpResolver;

    public CouponController(CouponService couponService,
                            CouponMapper couponMapper,
                            ClientIpResolver clientIpResolver) {
        this.couponService = couponService;
        this.couponMapper = couponMapper;
        this.clientIpResolver = clientIpResolver;
    }

    @Post(consumes = MediaType.APPLICATION_JSON, produces = MediaType.APPLICATION_JSON)
    public HttpResponse<CouponResponse> create(@Body @Valid CreateCouponRequest request) {
        Coupon coupon = couponService.createCoupon(request.code(), request.country(), request.maxUses());
        CouponResponse body = couponMapper.toResponse(coupon);
        return HttpResponse.created(body, URI.create("/api/coupons/" + body.code()));
    }

    @Get(value = "/{code}", produces = MediaType.APPLICATION_JSON)
    public CouponResponse get(@PathVariable String code) {
        return couponMapper.toResponse(couponService.getCoupon(code));
    }

    @Post(value = "/{code}/redemptions", consumes = MediaType.APPLICATION_JSON, produces = MediaType.APPLICATION_JSON)
    public HttpResponse<RedemptionResponse> redeem(@PathVariable String code,
                                                   @Body @Valid RedeemCouponRequest request,
                                                   HttpRequest<?> httpRequest) {
        String clientIp = clientIpResolver.resolve(httpRequest);
        RedemptionResult result = couponService.redeem(code, request.userId(), clientIp);
        return HttpResponse.created(couponMapper.toRedemptionResponse(result));
    }
}
