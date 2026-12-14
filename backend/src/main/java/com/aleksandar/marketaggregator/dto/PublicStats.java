package com.aleksandar.marketaggregator.dto;

import java.time.Instant;

public record PublicStats(long productCount,
                          long allMarketsProducts,
                          long offerCount,
                          long promotionCount,
                          long marketCount,
                          Instant lastUpdated) {
}
