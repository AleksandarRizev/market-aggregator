package com.aleksandar.marketaggregator.repository;

import java.util.Locale;

public enum ProductSort {
    RELEVANCE,
    POPULAR,
    PRICE_ASC,
    PRICE_DESC,
    NAME_ASC,
    SAVINGS_DESC,
    DISCOUNT_DESC,
    NEWEST;

    public static ProductSort parse(String value, ProductSort fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return ProductSort.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
