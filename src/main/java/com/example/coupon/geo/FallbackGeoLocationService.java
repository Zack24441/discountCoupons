package com.example.coupon.geo;

import io.micronaut.context.annotation.Primary;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import java.util.Optional;

/**
 * Primary {@link GeoLocationService}: resolves the country from the local database first and only
 * falls back to the remote provider when the local lookup yields nothing. This keeps the common
 * path network-free while still covering IPs the bundled database may not know.
 */
@Primary
@Singleton
public class FallbackGeoLocationService implements GeoLocationService {

    private final GeoLocationService primary;
    private final GeoLocationService fallback;

    public FallbackGeoLocationService(@Named("mmdb") GeoLocationService primary,
                                      @Named("ipApi") GeoLocationService fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public Optional<String> resolveCountryCode(String ipAddress) {
        Optional<String> local = primary.resolveCountryCode(ipAddress);
        return local.isPresent() ? local : fallback.resolveCountryCode(ipAddress);
    }
}
