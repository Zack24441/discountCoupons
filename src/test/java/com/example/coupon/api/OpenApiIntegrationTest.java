package com.example.coupon.api;

import io.micronaut.runtime.server.EmbeddedServer;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.restassured.RestAssured;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;

/** Verifies the generated OpenAPI spec and Swagger UI are served. */
@MicronautTest
class OpenApiIntegrationTest {

    @Inject
    EmbeddedServer server;

    @BeforeEach
    void setUp() {
        RestAssured.baseURI = "http://localhost";
        RestAssured.port = server.getPort();
    }

    @Test
    void swaggerUiIsServed() {
        given().when().get("/swagger-ui/index.html")
                .then().statusCode(200)
                .body(containsString("swagger-ui"));
    }

    @Test
    void openApiSpecIsServed() {
        given().when().get("/swagger/discount-coupons-api-0.1.yml")
                .then().statusCode(200)
                .body(containsString("openapi:"))
                .body(containsString("/api/coupons"))
                // redeem operation exposes the X-Forwarded-For header as a fillable parameter
                .body(containsString("X-Forwarded-For"));
    }
}
