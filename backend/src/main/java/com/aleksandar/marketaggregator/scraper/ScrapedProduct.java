package com.aleksandar.marketaggregator.scraper;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder(toBuilder = true)
public record ScrapedProduct(String externalId,
                             String name,
                             BigDecimal price,
                             String unit,
                             String rawCategory,
                             String unitPriceText,
                             BigDecimal regularPrice,
                             Integer discountPercent,
                             String promoLabel,
                             LocalDate promoEndsOn,
                             boolean available,
                             String brand) {
}
