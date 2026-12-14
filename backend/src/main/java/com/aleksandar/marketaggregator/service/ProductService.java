package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.Offer;
import com.aleksandar.marketaggregator.dto.ProductDtos.PriceDrop;
import com.aleksandar.marketaggregator.dto.ProductDtos.PriceHistoryResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.PricePoint;
import com.aleksandar.marketaggregator.dto.ProductDtos.PriceSeries;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductDetail;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.dto.PublicStats;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.PriceHistory;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.PriceHistoryRepository;
import com.aleksandar.marketaggregator.repository.ProductFilter;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.repository.ScrapeLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class ProductService {

    public static final int MAX_PAGE_SIZE = 60;

    private final ProductRepository productRepository;
    private final MarketProductRepository marketProductRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final MarketRepository marketRepository;
    private final ScrapeLogRepository scrapeLogRepository;
    private final ProductMapper mapper;
    private final CatalogPolicy catalog;

    public ProductService(ProductRepository productRepository, MarketProductRepository marketProductRepository,
                          PriceHistoryRepository priceHistoryRepository, MarketRepository marketRepository,
                          ScrapeLogRepository scrapeLogRepository, ProductMapper mapper, CatalogPolicy catalog) {
        this.productRepository = productRepository;
        this.marketProductRepository = marketProductRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.marketRepository = marketRepository;
        this.scrapeLogRepository = scrapeLogRepository;
        this.mapper = mapper;
        this.catalog = catalog;
    }

    public PageResponse<ProductSummary> search(ProductFilter filter, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE_SIZE));
        Page<Product> result = productRepository.search(filter, pageable);
        return PageResponse.of(result, mapper::toSummaries);
    }

    public Map<String, Long> countPerMarket(ProductFilter filter) {
        return productRepository.countPerMarket(filter);
    }

    public ProductDetail getDetail(Long id) {
        Product product = productRepository.findWithCategoryById(id)
                .orElseThrow(() -> ApiException.notFound("Производот не е пронајден"));
        return mapper.toDetail(product, marketProductRepository.findOffersForProduct(id));
    }

    public List<Offer> getOffers(Long id) {
        ensureExists(id);
        return mapper.toOffers(marketProductRepository.findOffersForProduct(id));
    }

    public PriceHistoryResponse getPriceHistory(Long id, int days) {
        ensureExists(id);
        int period = Math.clamp(days, 7, 365);
        Instant to = Instant.now();
        Instant from = to.minus(Duration.ofDays(period));

        Map<Long, List<PriceHistory>> byOffer = new LinkedHashMap<>();
        Map<Long, MarketProduct> offers = new LinkedHashMap<>();
        for (PriceHistory entry : priceHistoryRepository.findByProductId(id)) {
            MarketProduct mp = entry.getMarketProduct();
            offers.putIfAbsent(mp.getId(), mp);
            byOffer.computeIfAbsent(mp.getId(), k -> new ArrayList<>()).add(entry);
        }

        List<PriceSeries> series = new ArrayList<>();
        offers.values().stream()
                .sorted(Comparator.comparing(mp -> mp.getMarket().getId()))
                .forEach(mp -> {
                    List<PricePoint> points = new ArrayList<>();
                    PriceHistory before = null;
                    for (PriceHistory entry : byOffer.get(mp.getId())) {
                        if (entry.getRecordedAt().isBefore(from)) {
                            before = entry;
                        } else {
                            points.add(new PricePoint(entry.getRecordedAt(), entry.getPrice()));
                        }
                    }
                    if (before != null) {
                        points.addFirst(new PricePoint(from, before.getPrice()));
                    }
                    if (mp.isAvailable() && !points.isEmpty()) {
                        points.add(new PricePoint(to, mp.getCurrentPrice()));
                    }
                    if (!points.isEmpty()) {
                        series.add(new PriceSeries(MarketRef.of(mp.getMarket()), points));
                    }
                });
        return new PriceHistoryResponse(id, period, from, to, series);
    }

    public List<PriceDrop> getPriceDrops(int limit, int days) {
        int size = Math.clamp(limit, 1, 48);
        Instant since = Instant.now().minus(Duration.ofDays(Math.clamp(days, 1, 60)));
        List<MarketProduct> drops = marketProductRepository.findPriceDrops(since, catalog.minMarkets(), PageRequest.of(0, size * 3));

        List<MarketProduct> unique = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (MarketProduct mp : drops) {
            if (seen.add(mp.getProduct().getId())) {
                unique.add(mp);
            }
            if (unique.size() == size) {
                break;
            }
        }
        Map<Long, ProductSummary> summaries = new LinkedHashMap<>();
        mapper.toSummaries(unique.stream().map(MarketProduct::getProduct).toList())
                .forEach(s -> summaries.put(s.id(), s));

        return unique.stream().map(mp -> {
            BigDecimal drop = mp.getPreviousPrice().subtract(mp.getCurrentPrice());
            int percent = drop.multiply(BigDecimal.valueOf(100))
                    .divide(mp.getPreviousPrice(), 0, RoundingMode.HALF_UP).intValue();
            return new PriceDrop(summaries.get(mp.getProduct().getId()), MarketRef.of(mp.getMarket()),
                    mp.getPreviousPrice(), mp.getCurrentPrice(), drop, percent, mp.getPriceChangedAt());
        }).toList();
    }

    public List<ProductSummary> getRecent(int limit) {
        return mapper.toSummaries(productRepository.findRecent(catalog.minMarkets(), PageRequest.of(0, Math.clamp(limit, 1, 48))));
    }

    public List<ProductSummary> getRelated(Long id, int limit) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Производот не е пронајден"));
        if (product.getCategory() == null) {
            return List.of();
        }
        return mapper.toSummaries(productRepository.findRelated(product.getCategory().getId(), id,
                catalog.minMarkets(), PageRequest.of(0, Math.clamp(limit, 1, 24))));
    }

    public PublicStats getPublicStats() {
        return new PublicStats(
                productRepository.countByOfferCountGreaterThanEqual(catalog.minMarkets()),
                productRepository.countByOfferCountGreaterThanEqual(catalog.allMarkets()),
                marketProductRepository.countListedOffers(catalog.minMarkets()),
                marketProductRepository.countListedPromotions(catalog.minMarkets()),
                marketRepository.countByActiveTrue(),
                scrapeLogRepository.findLastSuccessfulFinish());
    }

    private void ensureExists(Long id) {
        if (!productRepository.existsById(id)) {
            throw ApiException.notFound("Производот не е пронајден");
        }
    }
}
