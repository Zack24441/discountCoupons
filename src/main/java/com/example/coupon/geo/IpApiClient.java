package com.example.coupon.geo;

import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.client.annotation.Client;

/**
 * Declarative HTTP client for the free ip-api.com geolocation service.
 * Base URL is configurable via {@code geo.ip-api.base-url}.
 */
@Client("${geo.ip-api.base-url:`http://ip-api.com`}")
public interface IpApiClient {

    @Get("/json/{ip}?fields=status,countryCode,message")
    IpApiResponse lookup(@PathVariable String ip);
}
