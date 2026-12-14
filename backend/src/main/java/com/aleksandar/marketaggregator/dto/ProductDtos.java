package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.dto.CategoryDtos.CategoryRef;
import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record OfferBrief(MarketRef market, BigDecimal price, Integer discountPercent, boolean cheapest) {
    }

    public record ProductSummary(Long id,
                                 String name,
                                 String slug,
                                 String brand,
                                 String imageUrl,
                                 String quantity,
                                 CategoryRef category,
                                 BigDecimal minPrice,
                                 BigDecimal maxPrice,
                                 BigDecimal savings,
                                 int offerCount,
                                 Integer maxDiscount,
                                 List<OfferBrief> offers) {
    }

    public record Offer(Long marketProductId,
                        MarketRef market,
                        String marketProductName,
                        String unit,
                        String unitPriceText,
                        BigDecimal unitPrice,
                        String unitPriceLabel,
                        BigDecimal currentPrice,
                        BigDecimal previousPrice,
                        BigDecimal regularPrice,
                        Integer discountPercent,
                        String promoLabel,
                        LocalDate promoEndsOn,
                        boolean available,
                        boolean cheapest,
                        Instant priceChangedAt,
                        Instant lastScrapedAt) {
    }

    public record ProductDetail(Long id,
                                String name,
                                String slug,
                                String description,
                                String brand,
                                String imageUrl,
                                String barcode,
                                String quantity,
                                CategoryRef category,
                                BigDecimal minPrice,
                                BigDecimal maxPrice,
                                BigDecimal savings,
                                int offerCount,
                                Integer maxDiscount,
                                Instant createdAt,
                                Instant updatedAt,
                                List<Offer> offers) {
    }

    public record PricePoint(Instant date, BigDecimal price) {
    }

    public record PriceSeries(MarketRef market, List<PricePoint> points) {
    }

    public record PriceHistoryResponse(Long productId, int days, Instant from, Instant to, List<PriceSeries> series) {
    }

    public record PriceDrop(ProductSummary product,
                            MarketRef market,
                            BigDecimal oldPrice,
                            BigDecimal newPrice,
                            BigDecimal dropAmount,
                            int dropPercent,
                            Instant changedAt) {
    }
}
