package com.example.coupon.api;

import com.example.coupon.api.dto.CouponResponse;
import com.example.coupon.api.dto.RedemptionResponse;
import com.example.coupon.domain.Coupon;
import com.example.coupon.domain.RedemptionResult;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps domain types to API responses. {@code componentModel = "jsr330"} makes the generated
 * implementation a {@code @Singleton} bean that Micronaut can inject.
 */
@Mapper(componentModel = "jsr330")
public interface CouponMapper {

    CouponResponse toResponse(Coupon coupon);

    @Mapping(target = "couponCode", source = "coupon.code")
    @Mapping(target = "userId", source = "redemption.userId")
    @Mapping(target = "redeemedAt", source = "redemption.redeemedAt")
    @Mapping(target = "currentUses", source = "coupon.currentUses")
    @Mapping(target = "maxUses", source = "coupon.maxUses")
    @Mapping(target = "remainingUses",
            expression = "java(result.coupon().maxUses() - result.coupon().currentUses())")
    RedemptionResponse toRedemptionResponse(RedemptionResult result);
}
