package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.model.Market;

import java.time.Instant;

public final class MarketDtos {

    private MarketDtos() {
    }

    public record MarketRef(Long id, String name, String slug, String brandColor, String logoUrl) {

        public static MarketRef of(Market market) {
            return market == null ? null
                    : new MarketRef(market.getId(), market.getName(), market.getSlug(), market.getBrandColor(),
                    market.getLogoUrl());
        }
    }

    public record MarketDto(Long id,
                            String name,
                            String slug,
                            String logoUrl,
                            String websiteUrl,
                            String brandColor,
                            boolean active,
                            long productCount,
                            long promotionCount,
                            Instant lastUpdated) {
    }
}
