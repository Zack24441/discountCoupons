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
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static io.restassured.RestAssured.given;
import static io.restassured.http.ContentType.JSON;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * End-to-end tests over real HTTP against a real PostgreSQL (provided by Test Resources) with
 * Flyway-applied schema. Only the external geo provider is mocked, so the full request →
 * controller → service → repository → DB path is exercised.
 */
@MicronautTest(transactional = false)
class CouponApiIntegrationTest {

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
        reset(geoLocationService);
    }

    @Test
    void createsCoupon_andReadsItBackCaseInsensitively() {
        given().contentType(JSON).body("""
                {"code":"WIOSNA","country":"PL","maxUses":2}""")
                .when().post("/api/coupons")
                .then().statusCode(201)
                .body("code", equalTo("WIOSNA"))
                .body("country", equalTo("PL"))
                .body("currentUses", equalTo(0))
                .body("maxUses", equalTo(2));

        given().when().get("/api/coupons/wiosna")
                .then().statusCode(200)
                .body("code", equalTo("WIOSNA"));
    }

    @Test
    void duplicateCode_isRejectedCaseInsensitively() {
        createCoupon("DUP", "PL", 1);

        given().contentType(JSON).body("""
                {"code":"dup","country":"PL","maxUses":1}""")
                .when().post("/api/coupons")
                .then().statusCode(409)
                .body("code", equalTo("DUPLICATE_COUPON_CODE"));
    }

    @Test
    void invalidPayload_returnsValidationError() {
        given().contentType(JSON).body("""
                {"code":"","country":"Poland","maxUses":-1}""")
                .when().post("/api/coupons")
                .then().statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test
    void createCoupon_withForbiddenCharactersInCode_returnsValidationError() {
        given().contentType(JSON).body("""
                {"code":"WIO SNA!","country":"PL","maxUses":2}""")
                .when().post("/api/coupons")
                .then().statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test
    void createCoupon_withExcessiveMaxUses_returnsValidationError() {
        given().contentType(JSON).body("""
                {"code":"BIGONE","country":"PL","maxUses":2000000}""")
                .when().post("/api/coupons")
                .then().statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test
    void redeem_withForbiddenCharactersInUserId_returnsValidationError() {
        given().contentType(JSON)
                .body("""
                        {"userId":"bad user/1"}""")
                .when().post("/api/coupons/anything/redemptions")
                .then().statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"));
    }

    @Test
    void redeem_happyPath_incrementsUsage() {
        createCoupon("SUMMER", "PL", 5);
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.of("PL"));

        redeem("summer", "user-1")
                .statusCode(201)
                .body("couponCode", equalTo("SUMMER"))
                .body("userId", equalTo("user-1"))
                .body("currentUses", equalTo(1))
                .body("maxUses", equalTo(5))
                .body("remainingUses", equalTo(4));
    }

    @Test
    void redeem_unknownCode_returnsNotFound() {
        redeem("ghost", "user-1")
                .statusCode(404)
                .body("code", equalTo("COUPON_NOT_FOUND"));
    }

    @Test
    void redeem_fromDisallowedCountry_returnsForbidden() {
        createCoupon("PLONLY", "PL", 5);
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.of("US"));

        redeem("PLONLY", "user-1")
                .statusCode(403)
                .body("code", equalTo("COUNTRY_NOT_ALLOWED"));
    }

    @Test
    void redeem_whenCountryUndetermined_returnsForbidden() {
        createCoupon("UNKNOWNGEO", "PL", 5);
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.empty());

        redeem("UNKNOWNGEO", "user-1")
                .statusCode(403)
                .body("code", equalTo("COUNTRY_NOT_ALLOWED"));
    }

    @Test
    void redeem_sameUserTwice_returnsConflict() {
        createCoupon("ONCE", "PL", 5);
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.of("PL"));

        redeem("ONCE", "user-1").statusCode(201);
        redeem("ONCE", "user-1")
                .statusCode(409)
                .body("code", equalTo("ALREADY_REDEEMED"));
    }

    @Test
    void redeem_whenExhausted_returnsConflict() {
        createCoupon("LIMIT", "PL", 1);
        when(geoLocationService.resolveCountryCode(anyString())).thenReturn(Optional.of("PL"));

        redeem("LIMIT", "user-1").statusCode(201);
        redeem("LIMIT", "user-2")
                .statusCode(409)
                .body("code", equalTo("COUPON_EXHAUSTED"));
    }

    // --- helpers ---

    private void createCoupon(String code, String country, int maxUses) {
        given().contentType(JSON)
                .body("{\"code\":\"%s\",\"country\":\"%s\",\"maxUses\":%d}".formatted(code, country, maxUses))
                .when().post("/api/coupons")
                .then().statusCode(201);
    }

    private ValidatableResponse redeem(String code, String userId) {
        return given().contentType(JSON)
                .header("X-Forwarded-For", "8.8.8.8")
                .body("{\"userId\":\"%s\"}".formatted(userId))
                .when().post("/api/coupons/" + code + "/redemptions")
                .then();
    }
}
