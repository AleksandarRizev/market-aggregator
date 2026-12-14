package com.aleksandar.marketaggregator.controller;

import com.aleksandar.marketaggregator.dto.AdminDtos.AdminStats;
import com.aleksandar.marketaggregator.dto.AdminDtos.MergeRequest;
import com.aleksandar.marketaggregator.dto.AdminDtos.ProductUpdateRequest;
import com.aleksandar.marketaggregator.dto.AdminDtos.ReclassifyResponse;
import com.aleksandar.marketaggregator.dto.AdminDtos.ScrapeLogDto;
import com.aleksandar.marketaggregator.dto.AdminDtos.ScrapeTriggerResponse;
import com.aleksandar.marketaggregator.dto.PageResponse;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductDetail;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.service.AdminService;
import com.aleksandar.marketaggregator.service.ProductImageService;
import com.aleksandar.marketaggregator.service.ProductMatchingService;
import com.aleksandar.marketaggregator.service.ScrapeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final ScrapeService scrapeService;
    private final ProductController productController;
    private final ProductMatchingService matchingService;
    private final ProductImageService imageService;

    public AdminController(AdminService adminService, ScrapeService scrapeService, ProductController productController,
                           ProductMatchingService matchingService, ProductImageService imageService) {
        this.adminService = adminService;
        this.scrapeService = scrapeService;
        this.productController = productController;
        this.matchingService = matchingService;
        this.imageService = imageService;
    }

    @PostMapping("/scrape/all")
    public ResponseEntity<ScrapeTriggerResponse> scrapeAll() {
        List<String> queued = scrapeService.triggerAsync("all");
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new ScrapeTriggerResponse("Ажурирањето започна", queued));
    }

    @PostMapping("/scrape/{marketSlug}")
    public ResponseEntity<ScrapeTriggerResponse> scrapeMarket(@PathVariable String marketSlug) {
        List<String> queued = scrapeService.triggerAsync(marketSlug);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new ScrapeTriggerResponse("Ажурирањето започна", queued));
    }

    @GetMapping("/scrape/logs")
    public PageResponse<ScrapeLogDto> logs(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return adminService.getLogs(null, page, size);
    }

    @GetMapping("/scrape/logs/{marketSlug}")
    public PageResponse<ScrapeLogDto> marketLogs(@PathVariable String marketSlug,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        adminService.getMarket(marketSlug);
        return adminService.getLogs(marketSlug, page, size);
    }

    @GetMapping("/stats")
    public AdminStats stats() {
        return adminService.getStats();
    }

    @GetMapping("/products")
    public PageResponse<ProductSummary> products(@RequestParam(required = false) String search,
                                                 @RequestParam(required = false) String category,
                                                 @RequestParam(required = false) String market,
                                                 @RequestParam(required = false) String sort,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return productController.find(category, search, market, null, null, false, 1,
                sort == null && (search == null || search.isBlank()) ? "newest" : sort, page, size);
    }

    @PutMapping("/products/{id}")
    public ProductDetail updateProduct(@PathVariable Long id, @Valid @RequestBody ProductUpdateRequest request) {
        return adminService.updateProduct(id, request);
    }

    @PostMapping("/products/{id}/merge")
    public ProductDetail merge(@PathVariable Long id, @Valid @RequestBody MergeRequest request) {
        return adminService.mergeProducts(id, request.sourceProductId());
    }

    @PostMapping("/market-products/{id}/detach")
    public ProductDetail detach(@PathVariable Long id) {
        return adminService.detachOffer(id);
    }

    @PostMapping("/products/reclassify")
    public ReclassifyResponse reclassify() {
        return new ReclassifyResponse(adminService.reclassifyProducts());
    }

    @PostMapping("/products/rematch")
    public ProductMatchingService.RematchReport rematch(@RequestParam(defaultValue = "false") boolean dryRun) {
        return matchingService.rematch(dryRun);
    }

    @GetMapping("/images/status")
    public ProductImageService.ImageJobStatus imageStatus() {
        return imageService.status();
    }

    @PostMapping("/images/start")
    public ResponseEntity<ProductImageService.ImageJobStatus> startImages(@RequestParam(defaultValue = "5000") int limit) {
        if (!imageService.start(limit)) {
            throw ApiException.conflict("Пребарувањето слики веќе работи или е исклучено");
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(imageService.status());
    }

    @PostMapping("/images/stop")
    public ProductImageService.ImageJobStatus stopImages() {
        imageService.stop();
        return imageService.status();
    }
}
