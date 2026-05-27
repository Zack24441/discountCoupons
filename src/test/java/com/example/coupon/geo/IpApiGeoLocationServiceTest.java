package com.example.coupon.geo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IpApiGeoLocationServiceTest {

    private IpApiClient client;
    private GeoLocationService service;

    @BeforeEach
    void setUp() {
        client = mock(IpApiClient.class);
        service = new IpApiGeoLocationService(client, Duration.ofMinutes(10), 1_000);
    }

    @Test
    void resolvesAndUpperCasesCountryCode() {
        when(client.lookup("8.8.8.8")).thenReturn(new IpApiResponse("success", "us", null));

        assertEquals(Optional.of("US"), service.resolveCountryCode("8.8.8.8"));
    }

    @Test
    void cachesSuccessfulLookups_callingTheRemoteOnce() {
        when(client.lookup("8.8.8.8")).thenReturn(new IpApiResponse("success", "US", null));

        service.resolveCountryCode("8.8.8.8");
        service.resolveCountryCode("8.8.8.8");

        verify(client, times(1)).lookup("8.8.8.8");
    }

    @Test
    void doesNotCacheFailures() {
        when(client.lookup("8.8.8.8")).thenReturn(new IpApiResponse("fail", null, "private range"));

        assertEquals(Optional.empty(), service.resolveCountryCode("8.8.8.8"));
        assertEquals(Optional.empty(), service.resolveCountryCode("8.8.8.8"));

        verify(client, times(2)).lookup("8.8.8.8");
    }

    @Test
    void returnsEmptyWhenRemoteThrows() {
        when(client.lookup("8.8.8.8")).thenThrow(new RuntimeException("timeout"));

        assertEquals(Optional.empty(), service.resolveCountryCode("8.8.8.8"));
    }
}
