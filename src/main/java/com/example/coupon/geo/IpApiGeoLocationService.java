package com.example.coupon.geo;

import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Optional;

/**
 * {@link GeoLocationService} backed by ip-api.com. Any failure (provider down, rate-limited,
 * non-routable IP) degrades to {@link Optional#empty()} so a flaky third party can never crash a
 * redemption request; the caller decides how to treat an unknown country.
 */
@Singleton
public class IpApiGeoLocationService implements GeoLocationService {

    private static final Logger LOG = LoggerFactory.getLogger(IpApiGeoLocationService.class);

    private final IpApiClient client;

    public IpApiGeoLocationService(IpApiClient client) {
        this.client = client;
    }

    @Override
    public Optional<String> resolveCountryCode(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return Optional.empty();
        }
        try {
            IpApiResponse response = client.lookup(ipAddress);
            if (response != null && response.isSuccess()
                    && response.countryCode() != null && !response.countryCode().isBlank()) {
                return Optional.of(response.countryCode().toUpperCase(Locale.ROOT));
            }
            LOG.debug("Geo lookup for {} returned no country (response={})", ipAddress, response);
            return Optional.empty();
        } catch (Exception e) {
            LOG.warn("Geo lookup for {} failed: {}", ipAddress, e.getMessage());
            return Optional.empty();
        }
    }
}
