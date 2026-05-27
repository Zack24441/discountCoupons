package com.example.coupon.geo;

import java.util.Optional;

/**
 * Resolves the ISO 3166-1 alpha-2 country code for a caller's IP address.
 *
 * <p>An interface so the implementation (an external geo-IP provider) is swappable and can be
 * mocked in tests. Returns {@link Optional#empty()} when the country cannot be determined
 * (unreachable provider, private/loopback address, etc.) rather than throwing, leaving the
 * business decision of how to treat "unknown" to the caller.</p>
 */
public interface GeoLocationService {

    Optional<String> resolveCountryCode(String ipAddress);
}
