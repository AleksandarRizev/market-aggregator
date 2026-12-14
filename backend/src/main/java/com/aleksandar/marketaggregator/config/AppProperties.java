package com.aleksandar.marketaggregator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Admin admin, Catalog catalog, Images images, Scraper scraper) {

    public record Jwt(String secret,
                      Duration accessTokenTtl,
                      Duration refreshTokenTtl,
                      String refreshCookieName,
                      boolean cookieSecure) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Admin(String email, String password) {
    }

    public record Catalog(int minMarkets, double matchThreshold) {
    }

    public record Images(boolean enabled, int delayMs, int nightlyLimit) {
    }

    public record Scraper(boolean enabled,
                          String cron,
                          String zone,
                          boolean scrapeOnEmptyDatabase,
                          String userAgent,
                          int minDelayMs,
                          int maxDelayMs,
                          int timeoutMs,
                          int retries,
                          Zur zur,
                          Vero vero,
                          Ramstore ramstore,
                          Kam kam) {

        public record Zur(String baseUrl, int org, int pageSize, int maxPages) {
        }

        public record Vero(String baseUrl, int storeCode, int maxPages) {
        }

        public record Ramstore(String url) {
        }

        public record Kam(String baseUrl, int shopId) {
        }
    }
}
