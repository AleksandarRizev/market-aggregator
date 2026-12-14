package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.CategoryDtos.CategoryDto;
import com.aleksandar.marketaggregator.dto.CategoryDtos.CategoryRef;
import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.service.CategoryService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;
    private final ProductController productController;

    public CategoryController(CategoryService categoryService, ProductController productController) {
        this.categoryService = categoryService;
        this.productController = productController;
    }

    @GetMapping
    public List<CategoryDto> tree() {
        return categoryService.getTree();
    }

    @GetMapping("/{slug}")
    @Transactional(readOnly = true)
    public CategoryRef category(@PathVariable String slug) {
        return CategoryRef.of(categoryService.getBySlug(slug));
    }

    @GetMapping("/{slug}/products")
    public PageResponse<ProductSummary> products(@PathVariable String slug,
                                                 @RequestParam(required = false) String market,
                                                 @RequestParam(required = false) BigDecimal minPrice,
                                                 @RequestParam(required = false) BigDecimal maxPrice,
                                                 @RequestParam(defaultValue = "false") boolean promo,
                                                 @RequestParam(defaultValue = "false") boolean allMarkets,
                                                 @RequestParam(required = false) String sort,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "24") int size) {
        return productController.list(slug, null, market, minPrice, maxPrice, promo, allMarkets, sort, page, size);
    }
}
