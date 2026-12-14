package com.aleksandar.marketaggregator.scraper;

import com.aleksandar.marketaggregator.util.PriceParser;
import com.aleksandar.marketaggregator.util.Quantity;
import com.aleksandar.marketaggregator.util.QuantityParser;
import com.aleksandar.marketaggregator.util.TextNormalizer;

import java.math.BigDecimal;
import java.time.LocalDate;

public abstract class AbstractMarketScraper implements MarketScraper {

    protected final ScraperHttpClient http;

    protected AbstractMarketScraper(ScraperHttpClient http) {
        this.http = http;
    }

    protected ScrapedProduct toProduct(String rawName, String rawPrice, String rawUnitPrice, String rawCategory,
                                       String rawAvailability, String rawRegularPrice, String rawDiscount,
                                       String rawPromoLabel, String rawPromoPeriod, String brand) {
        String originalName = TextNormalizer.collapseWhitespace(rawName);
        BigDecimal price = PriceParser.parsePrice(rawPrice);
        if (originalName == null || originalName.isEmpty() || price == null || price.signum() <= 0) {
            return null;
        }
        String name = TextNormalizer.repairLegacyEncoding(originalName);

        BigDecimal regular = PriceParser.parsePrice(rawRegularPrice);
        boolean onPromotion = regular != null && regular.compareTo(price) > 0;
        Integer discount = null;
        String promoLabel = null;
        LocalDate promoEnds = null;
        if (onPromotion) {
            discount = PriceParser.parsePercent(rawDiscount);
            if (discount == null) {
                discount = PriceParser.discountPercent(regular, price);
            }
            promoLabel = blankToNull(TextNormalizer.collapseWhitespace(rawPromoLabel));
            promoEnds = PriceParser.parseLastDate(rawPromoPeriod);
        } else {
            regular = null;
        }

        String category = blankToNull(TextNormalizer.collapseWhitespace(rawCategory));
        if (category != null && TextNormalizer.externalIdOf(category).equals(TextNormalizer.externalIdOf(originalName))) {
            category = null;
        }

        return ScrapedProduct.builder()
                .externalId(TextNormalizer.externalIdOf(originalName))
                .name(name)
                .price(price)
                .unit(QuantityParser.parse(name)
                        .or(() -> QuantityParser.fromUnitPrice(price, rawUnitPrice))
                        .map(Quantity::display)
                        .orElse(null))
                .rawCategory(category)
                .unitPriceText(blankToNull(TextNormalizer.collapseWhitespace(rawUnitPrice)))
                .regularPrice(regular)
                .discountPercent(discount)
                .promoLabel(promoLabel)
                .promoEndsOn(promoEnds)
                .available(isAvailable(rawAvailability))
                .brand(brand)
                .build();
    }

    private static boolean isAvailable(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String value = TextNormalizer.upper(text.trim());
        return !(value.startsWith("НЕ") || value.startsWith("NO"));
    }

    protected static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
