package com.example.coupon.geo;

import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.retry.annotation.Retryable;

/**
 * Declarative HTTP client for the free ip-api.com geolocation service (the fallback provider).
 * Connect/read timeouts are configured under {@code micronaut.http.services.ip-api}; a transient
 * failure is retried once before the caller degrades to "country unknown".
 */
@Client(id = "ip-api")
@Retryable(attempts = "2", delay = "250ms")
public interface IpApiClient {

    @Get("/json/{ip}?fields=status,countryCode,message")
    IpApiResponse lookup(@PathVariable String ip);
}
