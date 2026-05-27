package com.example.coupon.geo;

import io.micronaut.context.annotation.ConfigurationProperties;

/** Configuration for country-by-IP resolution (prefix {@code geo}). */
@ConfigurationProperties("geo")
public class GeoProperties {

    /** Request header carrying the originating client IP when behind a proxy/load balancer. */
    private String clientIpHeader = "X-Forwarded-For";

    /** Reject redemption of a country-restricted coupon when the caller's country is unknown. */
    private boolean rejectWhenCountryUnknown = true;

    public String getClientIpHeader() {
        return clientIpHeader;
    }

    public void setClientIpHeader(String clientIpHeader) {
        this.clientIpHeader = clientIpHeader;
    }

    public boolean isRejectWhenCountryUnknown() {
        return rejectWhenCountryUnknown;
    }

    public void setRejectWhenCountryUnknown(boolean rejectWhenCountryUnknown) {
        this.rejectWhenCountryUnknown = rejectWhenCountryUnknown;
    }
}
