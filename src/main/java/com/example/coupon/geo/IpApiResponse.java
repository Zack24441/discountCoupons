package com.example.coupon.geo;

import io.micronaut.serde.annotation.Serdeable;

/** Subset of the ip-api.com JSON response (fields=status,countryCode,message). */
@Serdeable.Deserializable
public record IpApiResponse(String status, String countryCode, String message) {

    public boolean isSuccess() {
        return "success".equalsIgnoreCase(status);
    }
}
