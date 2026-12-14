package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.AdminDtos.AdminStats;
import com.aleksandar.marketaggregator.dto.AdminDtos.MarketStatus;
import com.aleksandar.marketaggregator.dto.AdminDtos.ProductUpdateRequest;
import com.aleksandar.marketaggregator.dto.AdminDtos.ScrapeLogDto;
import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductDetail;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Category;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.model.ScrapeLog;
import com.aleksandar.marketaggregator.model.ScrapeStatus;
import com.aleksandar.marketaggregator.repository.CategoryRepository;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.PriceAlertRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.repository.ScrapeLogRepository;
import com.aleksandar.marketaggregator.repository.UserFavouriteRepository;
import com.aleksandar.marketaggregator.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AdminService {

    private final ProductRepository productRepository;
    private final MarketProductRepository marketProductRepository;
    private final MarketRepository marketRepository;
    private final CategoryRepository categoryRepository;
    private final ScrapeLogRepository scrapeLogRepository;
    private final UserRepository userRepository;
    private final UserFavouriteRepository favouriteRepository;
    private final PriceAlertRepository alertRepository;
    private final ScrapeService scrapeService;
    private final CategoryClassifier classifier;
    private final ProductService productService;
    private final ProductSplitter productSplitter;

    public AdminService(ProductRepository productRepository, MarketProductRepository marketProductRepository,
                        MarketRepository marketRepository, CategoryRepository categoryRepository,
                        ScrapeLogRepository scrapeLogRepository,
                        UserRepository userRepository, UserFavouriteRepository favouriteRepository,
                        PriceAlertRepository alertRepository, ScrapeService scrapeService,
                        CategoryClassifier classifier, ProductService productService,
                        ProductSplitter productSplitter) {
        this.productRepository = productRepository;
        this.marketProductRepository = marketProductRepository;
        this.marketRepository = marketRepository;
        this.categoryRepository = categoryRepository;
        this.scrapeLogRepository = scrapeLogRepository;
        this.userRepository = userRepository;
        this.favouriteRepository = favouriteRepository;
        this.alertRepository = alertRepository;
        this.scrapeService = scrapeService;
        this.classifier = classifier;
        this.productService = productService;
        this.productSplitter = productSplitter;
    }

    @Transactional(readOnly = true)
    public AdminStats getStats() {
        Map<Long, Long> offersPerMarket = new HashMap<>();
        for (Object[] row : marketProductRepository.countAvailablePerMarket()) {
            offersPerMarket.put((Long) row[0], (Long) row[1]);
        }
        Set<String> busy = scrapeService.getBusyMarkets();
        List<MarketStatus> markets = marketRepository.findAllByOrderByIdAsc().stream()
                .map(m -> new MarketStatus(
                        MarketRef.of(m),
                        offersPerMarket.getOrDefault(m.getId(), 0L),
                        busy.contains(m.getSlug()),
                        scrapeLogRepository.findFirstByMarketIdOrderByStartedAtDesc(m.getId()).map(ScrapeLogDto::of).orElse(null),
                        scrapeLogRepository.findFirstByMarketIdAndStatusOrderByStartedAtDesc(m.getId(), ScrapeStatus.SUCCESS)
                                .map(ScrapeLog::getFinishedAt).orElse(null)))
                .toList();
        return new AdminStats(
                productRepository.countByOfferCountGreaterThan(0),
                productRepository.countByOfferCountGreaterThan(1),
                marketProductRepository.countByAvailableTrue(),
                marketProductRepository.countByAvailableTrueAndDiscountPercentIsNotNull(),
                userRepository.count(),
                alertRepository.countByActiveTrue(),
                marketProductRepository.countByPriceChangedAtAfterAndPreviousPriceIsNotNull(
                        Instant.now().minus(Duration.ofHours(24))),
                productRepository.countByCategorySlug(CategoryClassifier.FALLBACK_SLUG),
                !busy.isEmpty(),
                markets);
    }

    @Transactional(readOnly = true)
    public PageResponse<ScrapeLogDto> getLogs(String marketSlug, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100));
        var logs = marketSlug == null
                ? scrapeLogRepository.findAllByOrderByStartedAtDesc(pageable)
                : scrapeLogRepository.findByMarketSlugOrderByStartedAtDesc(marketSlug, pageable);
        return PageResponse.of(logs, list -> list.stream().map(ScrapeLogDto::of).toList());
    }

    @Transactional
    public ProductDetail updateProduct(Long id, ProductUpdateRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Производот не е пронајден"));
        if (request.name() != null && !request.name().isBlank()) {
            String name = request.name().trim();
            if (!name.equals(product.getName())) {
                product.setName(name);
                product.setNameLocked(true);
            }
        }
        if (request.brand() != null) {
            product.setBrand(blankToNull(request.brand()));
        }
        if (request.imageUrl() != null) {
            String url = blankToNull(request.imageUrl());
            if (url != null && !url.matches("(?i)^https?://.+")) {
                throw ApiException.badRequest("Линкот до сликата мора да започнува со http:// или https://");
            }
            if (!java.util.Objects.equals(url, product.getImageUrl())) {
                product.setImageUrl(url);
                product.setImageSource(url == null ? null : "MANUAL");
            }
        }
        if (request.description() != null) {
            product.setDescription(blankToNull(request.description()));
        }
        if (request.barcode() != null) {
            product.setBarcode(blankToNull(request.barcode()));
        }
        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> ApiException.notFound("Категоријата не е пронајдена"));
            product.setCategory(category);
            product.setCategoryLocked(true);
        }
        productRepository.flush();
        return productService.getDetail(id);
    }

    @Transactional
    public ProductDetail mergeProducts(Long targetId, Long sourceId) {
        if (targetId.equals(sourceId)) {
            throw ApiException.badRequest("Не може да се спои производ сам со себе");
        }
        Product target = productRepository.findById(targetId)
                .orElseThrow(() -> ApiException.notFound("Целниот производ не е пронајден"));
        Product source = productRepository.findById(sourceId)
                .orElseThrow(() -> ApiException.notFound("Производот за спојување не е пронајден"));

        List<MarketProduct> targetOffers = marketProductRepository.findOffersForProduct(targetId);
        List<MarketProduct> sourceOffers = marketProductRepository.findOffersForProduct(sourceId);
        Set<Long> targetMarkets = targetOffers.stream().map(mp -> mp.getMarket().getId()).collect(Collectors.toSet());
        for (MarketProduct offer : sourceOffers) {
            if (targetMarkets.contains(offer.getMarket().getId())) {
                throw ApiException.conflict("Двата производи имаат понуда од " + offer.getMarket().getName()
                        + " - прво одвојте една од понудите");
            }
        }
        for (MarketProduct offer : sourceOffers) {
            offer.setProduct(target);
        }
        if (target.getImageUrl() == null) {
            target.setImageUrl(source.getImageUrl());
        }
        if (target.getBrand() == null) {
            target.setBrand(source.getBrand());
        }
        marketProductRepository.flush();
        favouriteRepository.reassignProduct(sourceId, targetId);
        alertRepository.reassignProduct(sourceId, targetId);
        productRepository.delete(source);
        productRepository.flush();
        productRepository.refreshPriceAggregates();
        log.info("Merged product {} into {}", sourceId, targetId);
        return productService.getDetail(targetId);
    }

    @Transactional
    public ProductDetail detachOffer(Long marketProductId) {
        MarketProduct offer = marketProductRepository.findById(marketProductId)
                .orElseThrow(() -> ApiException.notFound("Понудата не е пронајдена"));
        Product current = offer.getProduct();
        if (marketProductRepository.findOffersForProduct(current.getId()).size() < 2) {
            throw ApiException.badRequest("Производот има само една понуда");
        }
        Product product = productSplitter.split(List.of(offer), true).getFirst();
        log.info("Detached offer {} from product {} into new product {}", marketProductId, current.getId(), product.getId());
        return productService.getDetail(product.getId());
    }

    @Transactional
    public int reclassifyProducts() {
        Map<String, Category> categories = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getSlug, Function.identity()));
        Map<Long, String> slugByProduct = new HashMap<>();
        for (Object[] row : marketProductRepository.findClassificationInput()) {
            Long productId = (Long) row[0];
            if (!slugByProduct.containsKey(productId)) {
                slugByProduct.put(productId, classifier.classify((String) row[1], (String) row[2]));
            }
        }
        int changed = 0;
        for (Product product : productRepository.findAll()) {
            String slug = slugByProduct.get(product.getId());
            if (product.isCategoryLocked() || slug == null) {
                continue;
            }
            Category category = categories.getOrDefault(slug, categories.get(CategoryClassifier.FALLBACK_SLUG));
            if (product.getCategory() == null || !product.getCategory().getId().equals(category.getId())) {
                product.setCategory(category);
                changed++;
            }
        }
        log.info("Re-classification changed the category of {} products", changed);
        return changed;
    }

    @Transactional(readOnly = true)
    public Market getMarket(String slug) {
        return marketRepository.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Маркетот не е пронајден"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
