package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketDto;
import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.service.MarketService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/markets")
public class MarketController {

    private final MarketService marketService;
    private final ProductController productController;

    public MarketController(MarketService marketService, ProductController productController) {
        this.marketService = marketService;
        this.productController = productController;
    }

    @GetMapping
    public List<MarketDto> list() {
        return marketService.getAll();
    }

    @GetMapping("/{idOrSlug}")
    public MarketDto get(@PathVariable String idOrSlug) {
        return marketService.get(idOrSlug);
    }

    @GetMapping("/{idOrSlug}/products")
    public PageResponse<ProductSummary> products(@PathVariable String idOrSlug,
                                                 @RequestParam(required = false) String category,
                                                 @RequestParam(required = false) String search,
                                                 @RequestParam(required = false) BigDecimal minPrice,
                                                 @RequestParam(required = false) BigDecimal maxPrice,
                                                 @RequestParam(defaultValue = "false") boolean promo,
                                                 @RequestParam(defaultValue = "false") boolean allMarkets,
                                                 @RequestParam(required = false) String sort,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "24") int size) {
        String slug = marketService.resolve(idOrSlug).getSlug();
        return productController.list(category, search, slug, minPrice, maxPrice, promo, allMarkets, sort, page, size);
    }
}
