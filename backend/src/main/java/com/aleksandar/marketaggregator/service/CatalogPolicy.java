package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import org.springframework.stereotype.Component;

@Component
public class CatalogPolicy {

    private final int minMarkets;
    private final MarketRepository marketRepository;

    public CatalogPolicy(AppProperties properties, MarketRepository marketRepository) {
        this.minMarkets = Math.max(1, properties.catalog().minMarkets());
        this.marketRepository = marketRepository;
    }

    public int minMarkets() {
        return minMarkets;
    }

    public int allMarkets() {
        return Math.max(minMarkets, (int) marketRepository.countByActiveTrue());
    }
}
