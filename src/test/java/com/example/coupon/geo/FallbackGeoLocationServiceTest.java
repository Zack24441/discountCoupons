package com.example.coupon.geo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FallbackGeoLocationServiceTest {

    private GeoLocationService primary;
    private GeoLocationService fallback;
    private GeoLocationService service;

    @BeforeEach
    void setUp() {
        primary = mock(GeoLocationService.class);
        fallback = mock(GeoLocationService.class);
        service = new FallbackGeoLocationService(primary, fallback);
    }

    @Test
    void usesPrimary_andSkipsFallback_whenPrimaryResolves() {
        when(primary.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("PL"));

        assertEquals(Optional.of("PL"), service.resolveCountryCode("1.2.3.4"));
        verifyNoInteractions(fallback);
    }

    @Test
    void fallsBack_whenPrimaryCannotResolve() {
        when(primary.resolveCountryCode("1.2.3.4")).thenReturn(Optional.empty());
        when(fallback.resolveCountryCode("1.2.3.4")).thenReturn(Optional.of("US"));

        assertEquals(Optional.of("US"), service.resolveCountryCode("1.2.3.4"));
    }

    @Test
    void returnsEmpty_whenNeitherResolves() {
        when(primary.resolveCountryCode("1.2.3.4")).thenReturn(Optional.empty());
        when(fallback.resolveCountryCode("1.2.3.4")).thenReturn(Optional.empty());

        assertEquals(Optional.empty(), service.resolveCountryCode("1.2.3.4"));
    }
}
