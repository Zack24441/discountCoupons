package com.example.coupon.geo;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micronaut.context.annotation.Value;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

/**
 * {@link GeoLocationService} backed by ip-api.com, used as a fallback behind the local database.
 *
 * <p>Successful lookups are cached (Caffeine, TTL + bounded size) so repeated IPs don't hit the
 * remote service — important given its rate limits. Failures are NOT cached, so a transient error
 * or a temporarily missing IP can be retried. Any failure degrades to {@link Optional#empty()}.</p>
 */
@Singleton
@Named("ipApi")
public class IpApiGeoLocationService implements GeoLocationService {

    private static final Logger LOG = LoggerFactory.getLogger(IpApiGeoLocationService.class);

    private final IpApiClient client;
    private final Cache<String, String> cache;

    public IpApiGeoLocationService(
            IpApiClient client,
            @Value("${geo.ip-api.cache.ttl:24h}") Duration cacheTtl,
            @Value("${geo.ip-api.cache.max-size:50000}") long cacheMaxSize) {
        this.client = client;
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(cacheTtl)
                .maximumSize(cacheMaxSize)
                .build();
    }

    @Override
    public Optional<String> resolveCountryCode(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return Optional.empty();
        }
        String cached = cache.getIfPresent(ipAddress);
        if (cached != null) {
            return Optional.of(cached);
        }
        Optional<String> resolved = lookup(ipAddress);
        resolved.ifPresent(code -> cache.put(ipAddress, code)); // cache successes only
        return resolved;
    }

    private Optional<String> lookup(String ipAddress) {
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
