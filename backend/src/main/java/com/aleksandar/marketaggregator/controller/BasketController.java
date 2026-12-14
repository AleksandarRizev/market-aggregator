package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.PublicStats;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketComparison;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketRequest;
import com.aleksandar.marketaggregator.service.BasketService;
import com.aleksandar.marketaggregator.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BasketController {

    private final BasketService basketService;
    private final ProductService productService;

    public BasketController(BasketService basketService, ProductService productService) {
        this.basketService = basketService;
        this.productService = productService;
    }

    @PostMapping("/api/basket/compare")
    public BasketComparison compare(@Valid @RequestBody BasketRequest request) {
        return basketService.compare(request);
    }

    @GetMapping("/api/stats")
    public PublicStats stats() {
        return productService.getPublicStats();
    }
}
