package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.model.Category;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.PriceHistory;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.CategoryRepository;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.PriceHistoryRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.scraper.ScrapedProduct;
import com.aleksandar.marketaggregator.util.ProductNames;
import com.aleksandar.marketaggregator.util.Quantity;
import com.aleksandar.marketaggregator.util.QuantityParser;
import com.aleksandar.marketaggregator.util.TextNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ScrapeImportService {

    public record ImportResult(int scraped, int newOffers, int newProducts, int priceChanges, int markedUnavailable) {
    }

    private final MarketRepository marketRepository;
    private final ProductRepository productRepository;
    private final MarketProductRepository marketProductRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryClassifier classifier;

    public ScrapeImportService(MarketRepository marketRepository, ProductRepository productRepository,
                               MarketProductRepository marketProductRepository,
                               PriceHistoryRepository priceHistoryRepository, CategoryRepository categoryRepository,
                               CategoryClassifier classifier) {
        this.marketRepository = marketRepository;
        this.productRepository = productRepository;
        this.marketProductRepository = marketProductRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.categoryRepository = categoryRepository;
        this.classifier = classifier;
    }

    @Transactional
    public ImportResult importProducts(Long marketId, List<ScrapedProduct> items) {
        Market market = marketRepository.findById(marketId).orElseThrow();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        Map<String, ScrapedProduct> unique = new LinkedHashMap<>();
        for (ScrapedProduct item : items) {
            unique.putIfAbsent(item.externalId(), item);
        }

        ImportContext ctx = new ImportContext(market);
        int newOffers = 0;
        int newProducts = 0;
        int priceChanges = 0;

        for (ScrapedProduct item : unique.values()) {
            MarketProduct offer = ctx.existingOffers.get(item.externalId());
            if (offer == null) {
                Product product = ctx.findMatchingProduct(item);
                if (product == null) {
                    product = createProduct(item, ctx);
                    newProducts++;
                }
                offer = new MarketProduct();
                offer.setProduct(product);
                offer.setMarket(market);
                offer.setExternalId(item.externalId());
                offer.setCurrentPrice(item.price());
                offer.setPriceChangedAt(now);
                applyDetails(offer, item, now);
                marketProductRepository.save(offer);
                priceHistoryRepository.save(new PriceHistory(offer, item.price(), now));
                ctx.productsWithOffer.add(product.getId());
                newOffers++;
            } else {
                if (offer.getCurrentPrice().compareTo(item.price()) != 0) {
                    offer.setPreviousPrice(offer.getCurrentPrice());
                    offer.setCurrentPrice(item.price());
                    offer.setPriceChangedAt(now);
                    priceHistoryRepository.save(new PriceHistory(offer, item.price(), now));
                    priceChanges++;
                }
                applyDetails(offer, item, now);
            }
        }
        marketProductRepository.flush();

        int unavailable = marketProductRepository.markMissingAsUnavailable(market, now);
        int aggregates = productRepository.refreshPriceAggregates();
        log.info("{}: imported {} items - {} new offers ({} new products), {} price changes, {} unavailable, {} aggregates updated",
                market.getName(), unique.size(), newOffers, newProducts, priceChanges, unavailable, aggregates);
        return new ImportResult(unique.size(), newOffers, newProducts, priceChanges, unavailable);
    }

    private void applyDetails(MarketProduct offer, ScrapedProduct item, Instant now) {
        offer.setMarketProductName(truncate(item.name(), 450));
        offer.setRawCategory(truncate(item.rawCategory(), 300));
        offer.setUnit(item.unit());
        offer.setUnitPriceText(truncate(item.unitPriceText(), 150));
        offer.setRegularPrice(item.regularPrice());
        offer.setDiscountPercent(item.discountPercent());
        offer.setPromoLabel(truncate(item.promoLabel(), 150));
        offer.setPromoEndsOn(item.promoEndsOn());
        offer.setAvailable(item.available());
        offer.setLastScrapedAt(now);
    }

    private Product createProduct(ScrapedProduct item, ImportContext ctx) {
        String name = ProductNames.prettify(item.name());
        Optional<Quantity> quantity = QuantityParser.parse(item.name());

        Product product = new Product();
        product.setName(truncate(name, 400));
        product.setSlug(ctx.uniqueSlug(name));
        product.setBrand(item.brand());
        product.setQuantity(quantity.map(Quantity::display).orElse(null));
        product.setMatchKey(ProductNames.matchKey(item.name(), quantity.orElse(null)));
        product.setCategory(ctx.category(classifier.classify(item.rawCategory(), item.name())));
        product.setMinPrice(item.price());
        product.setMaxPrice(item.price());
        product.setOfferCount(1);
        productRepository.save(product);
        if (product.getMatchKey() != null) {
            ctx.productIdByMatchKey.putIfAbsent(product.getMatchKey(), product.getId());
        }
        return product;
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private final class ImportContext {

        final Map<String, MarketProduct> existingOffers;
        final Map<String, Long> productIdByMatchKey = new HashMap<>();
        final Set<Long> productsWithOffer;
        final Set<String> usedSlugs;
        final Map<String, Category> categoriesBySlug;

        ImportContext(Market market) {
            this.existingOffers = marketProductRepository.findByMarket(market).stream()
                    .collect(Collectors.toMap(MarketProduct::getExternalId, Function.identity(), (a, b) -> a));
            this.productsWithOffer = existingOffers.values().stream()
                    .map(mp -> mp.getProduct().getId())
                    .collect(Collectors.toCollection(HashSet::new));
            for (Object[] row : productRepository.findAllMatchKeys()) {
                productIdByMatchKey.merge((String) row[1], (Long) row[0], Math::min);
            }
            this.usedSlugs = new HashSet<>(productRepository.findAllSlugs());
            this.categoriesBySlug = categoryRepository.findAll().stream()
                    .collect(Collectors.toMap(Category::getSlug, Function.identity()));
        }

        Product findMatchingProduct(ScrapedProduct item) {
            String key = ProductNames.matchKey(item.name(), QuantityParser.parse(item.name()).orElse(null));
            if (key == null) {
                return null;
            }
            Long productId = productIdByMatchKey.get(key);
            if (productId == null || productsWithOffer.contains(productId)) {
                return null;
            }
            return productRepository.getReferenceById(productId);
        }

        Category category(String slug) {
            Category category = categoriesBySlug.get(slug);
            return category != null ? category : categoriesBySlug.get(CategoryClassifier.FALLBACK_SLUG);
        }

        String uniqueSlug(String name) {
            String base = TextNormalizer.slugify(name, 80);
            String slug = base;
            int suffix = 2;
            while (!usedSlugs.add(slug)) {
                slug = base + "-" + suffix++;
            }
            return slug;
        }
    }
}
