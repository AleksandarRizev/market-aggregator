package com.aleksandar.marketaggregator.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public record ProductFilter(Collection<Long> categoryIds,
                            String search,
                            Collection<String> marketSlugs,
                            BigDecimal minPrice,
                            BigDecimal maxPrice,
                            boolean onlyPromotions,
                            int minMarkets,
                            ProductSort sort) {

    public ProductFilter {
        categoryIds = categoryIds == null ? List.of() : categoryIds;
        marketSlugs = marketSlugs == null ? List.of() : marketSlugs;
        sort = sort == null ? ProductSort.POPULAR : sort;
        minMarkets = Math.max(1, minMarkets);
    }

    public boolean hasSearch() {
        return search != null && !search.isBlank();
    }

    public ProductFilter withoutMarkets() {
        return new ProductFilter(categoryIds, search, List.of(), minPrice, maxPrice, onlyPromotions, minMarkets, sort);
    }
}
