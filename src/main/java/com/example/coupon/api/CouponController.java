package com.example.coupon.api;

import com.example.coupon.api.dto.ApiError;
import com.example.coupon.api.dto.CouponResponse;
import com.example.coupon.api.dto.CreateCouponRequest;
import com.example.coupon.api.dto.RedeemCouponRequest;
import com.example.coupon.api.dto.RedemptionResponse;
import com.example.coupon.domain.Coupon;
import com.example.coupon.domain.CouponService;
import com.example.coupon.domain.RedemptionResult;
import com.example.coupon.geo.ClientIpResolver;
import com.example.coupon.geo.GeoLocationService;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.net.URI;

/**
 * Coupon REST API. Runs on the blocking executor because the handlers perform blocking
 * JDBC/transactional work and must not occupy the Netty event loop.
 *
 * <p>The caller's country is resolved here (outside any transaction) and passed to the service,
 * so a geolocation call never holds a database connection.</p>
 */
@Controller("/api/coupons")
@ExecuteOn(TaskExecutors.BLOCKING)
@Tag(name = "Coupons", description = "Create and redeem discount coupons")
public class CouponController {

    private final CouponService couponService;
    private final CouponMapper couponMapper;
    private final ClientIpResolver clientIpResolver;
    private final GeoLocationService geoLocationService;

    public CouponController(CouponService couponService,
                            CouponMapper couponMapper,
                            ClientIpResolver clientIpResolver,
                            GeoLocationService geoLocationService) {
        this.couponService = couponService;
        this.couponMapper = couponMapper;
        this.clientIpResolver = clientIpResolver;
        this.geoLocationService = geoLocationService;
    }

    @Post(consumes = MediaType.APPLICATION_JSON, produces = MediaType.APPLICATION_JSON)
    @Operation(summary = "Create a coupon",
            description = "Creates a coupon with a case-insensitive unique code, target country and usage limit.")
    @ApiResponse(responseCode = "201", description = "Coupon created",
            content = @Content(schema = @Schema(implementation = CouponResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid payload",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "A coupon with this code already exists",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public HttpResponse<CouponResponse> create(@Body @Valid CreateCouponRequest request) {
        Coupon coupon = couponService.createCoupon(request.code(), request.country(), request.maxUses());
        CouponResponse body = couponMapper.toResponse(coupon);
        return HttpResponse.created(body, URI.create("/api/coupons/" + body.code()));
    }

    @Get(value = "/{code}", produces = MediaType.APPLICATION_JSON)
    @Operation(summary = "Get a coupon by code", description = "Lookup is case-insensitive.")
    @ApiResponse(responseCode = "200", description = "Coupon found",
            content = @Content(schema = @Schema(implementation = CouponResponse.class)))
    @ApiResponse(responseCode = "404", description = "Coupon not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public CouponResponse get(@PathVariable String code) {
        return couponMapper.toResponse(couponService.getCoupon(code));
    }

    @Post(value = "/{code}/redemptions", consumes = MediaType.APPLICATION_JSON, produces = MediaType.APPLICATION_JSON)
    @Operation(summary = "Redeem a coupon",
            description = "Atomically claims one use for a user (first-come-first-served). "
                    + "The caller's country is resolved from the request IP (X-Forwarded-For).",
            parameters = @Parameter(
                    name = "X-Forwarded-For",
                    in = ParameterIn.HEADER,
                    required = false,
                    description = "Originating client IP, used to resolve the caller's country. "
                            + "Falls back to the socket address when absent.",
                    example = "188.146.0.1",
                    schema = @Schema(type = "string")))
    @ApiResponse(responseCode = "201", description = "Redeemed",
            content = @Content(schema = @Schema(implementation = RedemptionResponse.class)))
    @ApiResponse(responseCode = "403", description = "Caller's country is not allowed or could not be determined",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Coupon not found",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Coupon exhausted, or already redeemed by this user",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public HttpResponse<RedemptionResponse> redeem(@PathVariable String code,
                                                   @Body @Valid RedeemCouponRequest request,
                                                   HttpRequest<?> httpRequest) {
        String clientIp = clientIpResolver.resolve(httpRequest);
        String callerCountry = geoLocationService.resolveCountryCode(clientIp).orElse(null);
        RedemptionResult result = couponService.redeem(code, request.userId(), callerCountry);
        return HttpResponse.created(couponMapper.toRedemptionResponse(result));
    }
}
