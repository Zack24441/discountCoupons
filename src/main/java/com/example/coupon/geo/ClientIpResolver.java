package com.example.coupon.geo;

import io.micronaut.http.HttpRequest;
import jakarta.inject.Singleton;

import java.net.InetSocketAddress;

/**
 * Determines the originating client IP of a request. Prefers the configured forwarded header
 * (e.g. {@code X-Forwarded-For}) so it works behind a proxy/load balancer, falling back to the
 * socket's remote address.
 */
@Singleton
public class ClientIpResolver {

    private final String headerName;

    public ClientIpResolver(GeoProperties properties) {
        this.headerName = properties.getClientIpHeader();
    }

    public String resolve(HttpRequest<?> request) {
        String forwarded = request.getHeaders().get(headerName);
        if (forwarded != null && !forwarded.isBlank()) {
            // X-Forwarded-For is a comma-separated chain; the original client is the first hop.
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote != null && remote.getAddress() != null) {
            return remote.getAddress().getHostAddress();
        }
        return null;
    }
}
