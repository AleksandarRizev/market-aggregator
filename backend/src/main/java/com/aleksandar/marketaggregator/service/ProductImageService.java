package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.config.AppProperties;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class ProductImageService {

    private static final int MAX_CONSECUTIVE_BLOCKS = 5;

    public record ImageJobStatus(boolean running,
                                 int total,
                                 int processed,
                                 int found,
                                 int notFound,
                                 Instant startedAt,
                                 Instant finishedAt,
                                 String lastError,
                                 long withImage,
                                 long withoutImage) {
    }

    private final ProductRepository productRepository;
    private final MarketProductRepository marketProductRepository;
    private final BingImageSearch search;
    private final AppProperties.Images config;
    private final int minMarkets;
    private final TaskExecutor executor;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);
    private volatile int total;
    private volatile int processed;
    private volatile int found;
    private volatile int notFound;
    private volatile Instant startedAt;
    private volatile Instant finishedAt;
    private volatile String lastError;

    public ProductImageService(ProductRepository productRepository, MarketProductRepository marketProductRepository,
                               BingImageSearch search, AppProperties properties,
                               @Qualifier("imageExecutor") TaskExecutor executor) {
        this.productRepository = productRepository;
        this.marketProductRepository = marketProductRepository;
        this.search = search;
        this.config = properties.images();
        this.minMarkets = properties.catalog().minMarkets();
        this.executor = executor;
    }

    public ImageJobStatus status() {
        return new ImageJobStatus(running.get(), total, processed, found, notFound, startedAt, finishedAt, lastError,
                productRepository.countListedWithImage(minMarkets),
                productRepository.countListedWithoutImage(minMarkets));
    }

    public boolean start(int limit) {
        if (!config.enabled() || !running.compareAndSet(false, true)) {
            return false;
        }
        cancelRequested.set(false);
        executor.execute(() -> {
            try {
                run(Math.max(1, limit));
            } catch (Exception e) {
                lastError = e.getMessage();
                log.error("Image job failed", e);
            } finally {
                finishedAt = Instant.now();
                running.set(false);
            }
        });
        return true;
    }

    public void startNightlyBatch() {
        start(config.nightlyLimit());
    }

    public void stop() {
        cancelRequested.set(true);
    }

    private void run(int limit) {
        List<Object[]> todo = productRepository.findListedWithoutImage(minMarkets, PageRequest.of(0, limit));
        total = todo.size();
        processed = 0;
        found = 0;
        notFound = 0;
        lastError = null;
        startedAt = Instant.now();
        finishedAt = null;
        log.info("Image job started for {} products", total);

        int consecutiveBlocks = 0;
        for (Object[] row : todo) {
            if (cancelRequested.get()) {
                lastError = "Прекинато од администратор";
                break;
            }
            Long productId = (Long) row[0];
            String name = searchQuery(productId, (String) row[1]);
            try {
                BingImageSearch.SearchResult result = search.firstImage(name);
                if (result.blocked()) {
                    consecutiveBlocks++;
                    if (consecutiveBlocks >= MAX_CONSECUTIVE_BLOCKS) {
                        lastError = "Пребарувачот ги одбива барањата - обидете се подоцна";
                        log.warn("Image search seems blocked, stopping the job");
                        break;
                    }
                } else {
                    consecutiveBlocks = 0;
                }
                Optional<String> url = result.imageUrl();
                if (url.isPresent()) {
                    productRepository.setAutoImage(productId, url.get());
                    found++;
                } else {
                    notFound++;
                }
            } catch (IOException e) {
                notFound++;
                lastError = e.getMessage();
                log.debug("Image search failed for '{}': {}", name, e.getMessage());
            }
            processed++;
            sleep(config.delayMs());
        }
        log.info("Image job finished: {} of {} products got an image", found, processed);
    }

    private String searchQuery(Long productId, String displayName) {
        List<String> names = marketProductRepository.findNamesByProductId(productId);
        return names.stream()
                .filter(n -> !n.contains(".") && n.trim().split("\\s+").length >= 2)
                .min(java.util.Comparator.comparingInt(String::length))
                .orElse(displayName);
    }

    private static void sleep(int millis) {
        try {
            Thread.sleep(Math.max(0, millis));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
