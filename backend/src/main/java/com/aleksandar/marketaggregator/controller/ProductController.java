package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.Offer;
import com.aleksandar.marketaggregator.dto.ProductDtos.PriceDrop;
import com.aleksandar.marketaggregator.dto.ProductDtos.PriceHistoryResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductDetail;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.repository.ProductFilter;
import com.aleksandar.marketaggregator.repository.ProductSort;
import com.aleksandar.marketaggregator.service.CatalogPolicy;
import com.aleksandar.marketaggregator.service.CategoryService;
import com.aleksandar.marketaggregator.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final CategoryService categoryService;
    private final CatalogPolicy catalog;

    public ProductController(ProductService productService, CategoryService categoryService, CatalogPolicy catalog) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.catalog = catalog;
    }

    @GetMapping
    public PageResponse<ProductSummary> list(@RequestParam(required = false) String category,
                                             @RequestParam(required = false) String search,
                                             @RequestParam(required = false) String market,
                                             @RequestParam(required = false) BigDecimal minPrice,
                                             @RequestParam(required = false) BigDecimal maxPrice,
                                             @RequestParam(defaultValue = "false") boolean promo,
                                             @RequestParam(defaultValue = "false") boolean allMarkets,
                                             @RequestParam(required = false) String sort,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "24") int size) {
        return find(category, search, market, minPrice, maxPrice, promo,
                allMarkets ? catalog.allMarkets() : catalog.minMarkets(), sort, page, size);
    }

    PageResponse<ProductSummary> find(String category, String search, String market, BigDecimal minPrice,
                                      BigDecimal maxPrice, boolean promo, int minMarkets, String sort, int page,
                                      int size) {
        List<Long> categoryIds = category == null || category.isBlank() ? List.of() : categoryService.resolveIds(category);
        ProductSort defaultSort = search != null && !search.isBlank() ? ProductSort.RELEVANCE : ProductSort.POPULAR;
        ProductFilter filter = new ProductFilter(categoryIds, search, splitSlugs(market), minPrice, maxPrice, promo,
                minMarkets, ProductSort.parse(sort, defaultSort));
        return productService.search(filter, page, size);
    }

    @GetMapping("/facets")
    public Map<String, Long> facets(@RequestParam(required = false) String category,
                                    @RequestParam(required = false) String search,
                                    @RequestParam(required = false) BigDecimal minPrice,
                                    @RequestParam(required = false) BigDecimal maxPrice,
                                    @RequestParam(defaultValue = "false") boolean promo,
                                    @RequestParam(defaultValue = "false") boolean allMarkets) {
        List<Long> categoryIds = category == null || category.isBlank() ? List.of() : categoryService.resolveIds(category);
        ProductFilter filter = new ProductFilter(categoryIds, search, List.of(), minPrice, maxPrice, promo,
                allMarkets ? catalog.allMarkets() : catalog.minMarkets(), ProductSort.POPULAR);
        return productService.countPerMarket(filter);
    }

    @GetMapping("/search")
    public PageResponse<ProductSummary> search(@RequestParam("q") String query,
                                               @RequestParam(required = false) String category,
                                               @RequestParam(required = false) String market,
                                               @RequestParam(required = false) BigDecimal minPrice,
                                               @RequestParam(required = false) BigDecimal maxPrice,
                                               @RequestParam(defaultValue = "false") boolean promo,
                                               @RequestParam(defaultValue = "false") boolean allMarkets,
                                               @RequestParam(required = false) String sort,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "24") int size) {
        return list(category, query, market, minPrice, maxPrice, promo, allMarkets,
                sort == null ? ProductSort.RELEVANCE.name() : sort, page, size);
    }

    @GetMapping("/promotions")
    public PageResponse<ProductSummary> promotions(@RequestParam(required = false) String category,
                                                   @RequestParam(required = false) String market,
                                                   @RequestParam(required = false) BigDecimal minPrice,
                                                   @RequestParam(required = false) BigDecimal maxPrice,
                                                   @RequestParam(defaultValue = "false") boolean allMarkets,
                                                   @RequestParam(required = false) String sort,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "24") int size) {
        return list(category, null, market, minPrice, maxPrice, true, allMarkets,
                sort == null ? ProductSort.DISCOUNT_DESC.name() : sort, page, size);
    }

    @GetMapping("/price-drops")
    public List<PriceDrop> priceDrops(@RequestParam(defaultValue = "12") int limit,
                                      @RequestParam(defaultValue = "7") int days) {
        return productService.getPriceDrops(limit, days);
    }

    @GetMapping("/recent")
    public List<ProductSummary> recent(@RequestParam(defaultValue = "12") int limit) {
        return productService.getRecent(limit);
    }

    @GetMapping("/{id}")
    public ProductDetail detail(@PathVariable Long id) {
        return productService.getDetail(id);
    }

    @GetMapping("/{id}/prices")
    public List<Offer> prices(@PathVariable Long id) {
        return productService.getOffers(id);
    }

    @GetMapping("/{id}/price-history")
    public PriceHistoryResponse priceHistory(@PathVariable Long id, @RequestParam(defaultValue = "30") int days) {
        return productService.getPriceHistory(id, days);
    }

    @GetMapping("/{id}/related")
    public List<ProductSummary> related(@PathVariable Long id, @RequestParam(defaultValue = "8") int limit) {
        return productService.getRelated(id, limit);
    }

    static List<String> splitSlugs(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
