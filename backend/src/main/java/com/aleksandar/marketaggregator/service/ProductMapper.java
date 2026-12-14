package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.CategoryDtos.CategoryRef;
import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.ProductDtos.Offer;
import com.aleksandar.marketaggregator.dto.ProductDtos.OfferBrief;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductDetail;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.util.Quantity;
import com.aleksandar.marketaggregator.util.QuantityParser;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class ProductMapper {

    private static final Comparator<MarketProduct> BY_PRICE =
            Comparator.comparing(MarketProduct::getCurrentPrice).thenComparing(mp -> mp.getMarket().getId());

    private final MarketProductRepository marketProductRepository;

    public ProductMapper(MarketProductRepository marketProductRepository) {
        this.marketProductRepository = marketProductRepository;
    }

    public List<ProductSummary> toSummaries(List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        Map<Long, List<MarketProduct>> offers = loadAvailableOffers(products.stream().map(Product::getId).toList());
        return products.stream()
                .map(p -> toSummary(p, offers.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    public Map<Long, List<MarketProduct>> loadAvailableOffers(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return marketProductRepository.findOffersForProducts(productIds).stream()
                .filter(MarketProduct::isAvailable)
                .collect(Collectors.groupingBy(mp -> mp.getProduct().getId()));
    }

    public ProductSummary toSummary(Product product, List<MarketProduct> availableOffers) {
        List<MarketProduct> sorted = availableOffers.stream().sorted(BY_PRICE).toList();
        BigDecimal min = sorted.isEmpty() ? null : sorted.getFirst().getCurrentPrice();
        List<OfferBrief> briefs = sorted.stream()
                .map(mp -> new OfferBrief(MarketRef.of(mp.getMarket()), mp.getCurrentPrice(), mp.getDiscountPercent(),
                        sorted.size() > 1 && mp.getCurrentPrice().compareTo(min) == 0))
                .toList();
        return new ProductSummary(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getBrand(),
                product.getImageUrl(),
                product.getQuantity(),
                CategoryRef.of(product.getCategory()),
                product.getMinPrice(),
                product.getMaxPrice(),
                product.getSavings(),
                product.getOfferCount(),
                product.getMaxDiscount(),
                briefs);
    }

    public List<Offer> toOffers(List<MarketProduct> offers) {
        BigDecimal cheapest = offers.stream()
                .filter(MarketProduct::isAvailable)
                .map(MarketProduct::getCurrentPrice)
                .min(BigDecimal::compareTo)
                .orElse(null);
        long availableCount = offers.stream().filter(MarketProduct::isAvailable).count();
        return offers.stream()
                .map(mp -> toOffer(mp, availableCount > 1 && mp.isAvailable() && cheapest != null
                        && mp.getCurrentPrice().compareTo(cheapest) == 0))
                .toList();
    }

    private Offer toOffer(MarketProduct mp, boolean cheapest) {
        Optional<Quantity> quantity = QuantityParser.parse(mp.getMarketProductName())
                .or(() -> QuantityParser.parse(mp.getUnit()))
                .or(() -> QuantityParser.soldByWeight(mp.getMarketProductName()));
        return new Offer(
                mp.getId(),
                MarketRef.of(mp.getMarket()),
                mp.getMarketProductName(),
                mp.getUnit(),
                mp.getUnitPriceText(),
                quantity.map(q -> q.unitPrice(mp.getCurrentPrice())).orElse(null),
                quantity.map(Quantity::unitPriceLabel).orElse(null),
                mp.getCurrentPrice(),
                mp.getPreviousPrice(),
                mp.getRegularPrice(),
                mp.getDiscountPercent(),
                mp.getPromoLabel(),
                mp.getPromoEndsOn(),
                mp.isAvailable(),
                cheapest,
                mp.getPriceChangedAt(),
                mp.getLastScrapedAt());
    }

    public ProductDetail toDetail(Product product, List<MarketProduct> offers) {
        return new ProductDetail(
                product.getId(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getBrand(),
                product.getImageUrl(),
                product.getBarcode(),
                product.getQuantity(),
                CategoryRef.of(product.getCategory()),
                product.getMinPrice(),
                product.getMaxPrice(),
                product.getSavings(),
                product.getOfferCount(),
                product.getMaxDiscount(),
                product.getCreatedAt(),
                product.getUpdatedAt(),
                toOffers(offers));
    }
}
