package com.example.coupon.geo;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the bundled DB-IP Lite database directly (no network). */
class MmdbGeoLocationServiceTest {

    private final GeoLocationService service =
            new MmdbGeoLocationService("geoip/dbip-country-lite.mmdb.gz");

    @Test
    void resolvesPublicIpv4ToIsoCountryCode() {
        // 8.8.8.8 (Google Public DNS) is registered to the US.
        assertEquals(Optional.of("US"), service.resolveCountryCode("8.8.8.8"));
    }

    @Test
    void resolvesAnotherPublicIp() {
        assertTrue(service.resolveCountryCode("1.1.1.1").isPresent());
    }

    @Test
    void returnsEmptyForPrivateAddress() {
        assertEquals(Optional.empty(), service.resolveCountryCode("192.168.0.1"));
    }

    @Test
    void returnsEmptyForNonIpInput() {
        assertEquals(Optional.empty(), service.resolveCountryCode("not-an-ip"));
    }

    @Test
    void returnsEmptyForBlankInput() {
        assertEquals(Optional.empty(), service.resolveCountryCode("  "));
    }
}
