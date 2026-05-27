package com.example.coupon.geo;

import com.maxmind.db.CHMCache;
import com.maxmind.geoip2.DatabaseReader;
import com.maxmind.geoip2.model.CountryResponse;
import com.maxmind.geoip2.record.Country;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Named;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Optional;
import java.util.zip.GZIPInputStream;

/**
 * Local IP→country lookup against a bundled MaxMind-format database (DB-IP IP-to-Country Lite).
 * Lookups are fully in-process — no network call — which removes the per-request latency, rate
 * limit and availability dependency of a remote provider.
 *
 * <p>{@code @Context} so the (one-off) database load happens at startup rather than on the first
 * request. If the database can't be loaded the service degrades to {@link Optional#empty()} so the
 * application still starts and the configured fallback provider takes over.</p>
 */
@Context
@Named("mmdb")
public class MmdbGeoLocationService implements GeoLocationService {

    private static final Logger LOG = LoggerFactory.getLogger(MmdbGeoLocationService.class);

    private final DatabaseReader reader; // null when the database is unavailable

    public MmdbGeoLocationService(
            @Value("${geo.mmdb.resource-path:geoip/dbip-country-lite.mmdb.gz}") String resourcePath) {
        this.reader = load(resourcePath);
    }

    private static DatabaseReader load(String resourcePath) {
        ClassLoader cl = MmdbGeoLocationService.class.getClassLoader();
        try (InputStream raw = cl.getResourceAsStream(resourcePath)) {
            if (raw == null) {
                LOG.warn("GeoIP database '{}' not found on classpath; local lookups disabled, "
                        + "redemptions will rely on the fallback provider.", resourcePath);
                return null;
            }
            InputStream data = resourcePath.endsWith(".gz") ? new GZIPInputStream(raw) : raw;
            DatabaseReader db = new DatabaseReader.Builder(data).withCache(new CHMCache()).build();
            LOG.info("Loaded GeoIP database '{}' ({}).", resourcePath, db.getMetadata().getDatabaseType());
            return db;
        } catch (IOException e) {
            LOG.warn("Failed to load GeoIP database '{}': {}", resourcePath, e.getMessage());
            return null;
        }
    }

    @Override
    public Optional<String> resolveCountryCode(String ipAddress) {
        if (reader == null || ipAddress == null || ipAddress.isBlank()) {
            return Optional.empty();
        }
        InetAddress address = parseLiteral(ipAddress.trim());
        if (address == null) {
            return Optional.empty();
        }
        try {
            return reader.tryCountry(address)
                    .map(CountryResponse::getCountry)
                    .map(Country::getIsoCode)
                    .filter(code -> !code.isBlank())
                    .map(code -> code.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            LOG.debug("GeoIP lookup failed for {}: {}", ipAddress, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Parses an IPv4/IPv6 literal without ever performing a DNS lookup (the value may come from a
     * client-controlled header). Only a numeric IPv4 ({@code [0-9.]}) or a colon-bearing IPv6
     * literal is accepted; anything else — including all-hex hostnames like {@code cafe} or
     * {@code dead.beef} — returns {@code null} before reaching {@link InetAddress#getByName}, so it
     * can never trigger name resolution.
     */
    private static InetAddress parseLiteral(String value) {
        boolean ipv4 = value.indexOf('.') >= 0 && value.matches("[0-9.]+");
        boolean ipv6 = value.indexOf(':') >= 0 && value.matches("[0-9A-Fa-f:.]+");
        if (!ipv4 && !ipv6) {
            return null;
        }
        try {
            return InetAddress.getByName(value);
        } catch (UnknownHostException e) {
            return null;
        }
    }

    @PreDestroy
    void close() throws IOException {
        if (reader != null) {
            reader.close();
        }
    }
}
