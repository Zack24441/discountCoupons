package com.example.coupon.repository;

import com.example.coupon.domain.CouponRedemption;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface CouponRedemptionRepository extends CrudRepository<CouponRedemption, Long> {

    boolean existsByCouponIdAndUserId(Long couponId, String userId);
}
