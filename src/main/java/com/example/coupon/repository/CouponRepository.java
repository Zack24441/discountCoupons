package com.example.coupon.repository;

import com.example.coupon.domain.Coupon;
import io.micronaut.data.annotation.Query;
import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;

import java.util.Optional;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface CouponRepository extends CrudRepository<Coupon, Long> {

    /** Lookup by the normalised (upper-cased) code. */
    Optional<Coupon> findByCode(String code);

    boolean existsByCode(String code);

    /**
     * Atomically claims one use of the coupon, first-come-first-served.
     *
     * <p>The {@code current_uses < max_uses} guard is evaluated by the database under a
     * row lock, so concurrent callers cannot exceed {@code max_uses} and no application-level
     * locking is required. Returns the number of rows updated: {@code 1} when a use was
     * claimed, {@code 0} when the coupon is already exhausted.</p>
     */
    @Query("UPDATE coupon SET current_uses = current_uses + 1 WHERE id = :id AND current_uses < max_uses")
    long incrementUsageIfAvailable(Long id);
}
