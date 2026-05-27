package com.example.coupon.api;

import com.example.coupon.geo.FallbackGeoLocationService;
import com.example.coupon.geo.GeoLocationService;
import com.example.coupon.repository.CouponRedemptionRepository;
import io.micronaut.context.annotation.Primary;
import com.example.coupon.repository.CouponRepository;
import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.annotation.MockBean;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.restassured.RestAssured;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Proves the "first-come-first-served" usage cap holds under heavy contention: with many more
 * concurrent redemptions than the coupon allows, exactly {@code maxUses} succeed and the rest are
 * rejected as exhausted — and the persisted counter never exceeds the cap (no lost updates).
 */
@MicronautTest(transactional = false)
class CouponConcurrencyIntegrationTest {

    private static final int MAX_USES = 50;
    private static final int CONCURRENT_ATTEMPTS = 200;

    @Inject
    EmbeddedServer server;
    @Inject
    CouponRepository couponRepository;
    @Inject
    CouponRedemptionRepository redemptionRepository;
    @Inject
    GeoLocationService geoLocationService;

    @MockBean(FallbackGeoLocationService.class)
    @Primary
    GeoLocationService mockGeoLocationService() {
        return mock(GeoLocationService.class);
    }

    @BeforeEach
    void setUp() {
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = server.getPort();
        redemptionRepository.deleteAll();
        couponRepository.deleteAll();
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.of("PL"));
    }

    @Test
    void concurrentRedemptions_neverExceedMaxUses() throws Exception {
        given().contentType(JSON)
                .body("{\"code\":\"RUSH\",\"country\":\"PL\",\"maxUses\":%d}".formatted(MAX_USES))
                .when().post("/api/coupons")
                .then().statusCode(201);

        ExecutorService pool = Executors.newFixedThreadPool(32);
        CountDownLatch startGun = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger exhausted = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < CONCURRENT_ATTEMPTS; i++) {
            String userId = "user-" + i;
            futures.add(pool.submit(() -> {
                startGun.await(); // release all threads at once for maximum contention
                int status = given().contentType(JSON)
                        .header("X-Forwarded-For", "8.8.8.8")
                        .body("{\"userId\":\"%s\"}".formatted(userId))
                        .when().post("/api/coupons/rush/redemptions")
                        .then().extract().statusCode();
                if (status == 201) {
                    succeeded.incrementAndGet();
                } else if (status == 409) {
                    exhausted.incrementAndGet();
                }
                return null;
            }));
        }

        startGun.countDown();
        for (Future<?> future : futures) {
            future.get(60, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(MAX_USES, succeeded.get(), "exactly maxUses redemptions should succeed");
        assertEquals(CONCURRENT_ATTEMPTS - MAX_USES, exhausted.get(), "the rest should be rejected as exhausted");

        int currentUses = given().when().get("/api/coupons/RUSH")
                .then().statusCode(200)
                .extract().path("currentUses");
        assertEquals(MAX_USES, currentUses, "persisted usage counter must equal the cap");
    }
}
