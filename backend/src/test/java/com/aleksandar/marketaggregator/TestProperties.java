package com.aleksandar.marketaggregator;

import com.aleksandar.marketaggregator.config.AppProperties;

import java.time.Duration;
import java.util.List;

public final class TestProperties {

    private TestProperties() {
    }

    public static AppProperties create() {
        return new AppProperties(
                new AppProperties.Jwt("x", Duration.ofMinutes(15), Duration.ofDays(30), "c", false),
                new AppProperties.Cors(List.of()),
                new AppProperties.Admin(null, null),
                new AppProperties.Catalog(2, 0.75),
                new AppProperties.Images(false, 0, 0),
                new AppProperties.Scraper(false, "", "Europe/Skopje", false, "test", 0, 0, 1000, 0,
                        new AppProperties.Scraper.Zur("http://localhost/", 21, 500, 1),
                        new AppProperties.Scraper.Vero("http://localhost/", 97, 1),
                        new AppProperties.Scraper.Ramstore("http://localhost/"),
                        new AppProperties.Scraper.Kam("http://localhost/", 22)));
    }
}
