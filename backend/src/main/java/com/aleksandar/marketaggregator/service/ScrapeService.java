package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.ScrapeLog;
import com.aleksandar.marketaggregator.model.ScrapeStatus;
import com.aleksandar.marketaggregator.model.ScrapeTrigger;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.ScrapeLogRepository;
import com.aleksandar.marketaggregator.scraper.MarketScraper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ScrapeService {

    private static final int MAX_ERROR_LENGTH = 2000;

    private final Map<String, MarketScraper> scrapers;
    private final MarketRepository marketRepository;
    private final ScrapeLogRepository scrapeLogRepository;
    private final ScrapeImportService importService;
    private final PriceAlertService priceAlertService;
    private final ProductMatchingService matchingService;
    private final ProductImageService imageService;
    private final TaskExecutor executor;

    private final Set<String> busy = ConcurrentHashMap.newKeySet();

    public ScrapeService(List<MarketScraper> scrapers, MarketRepository marketRepository,
                         ScrapeLogRepository scrapeLogRepository, ScrapeImportService importService,
                         PriceAlertService priceAlertService, ProductMatchingService matchingService,
                         ProductImageService imageService, @Qualifier("scrapeExecutor") TaskExecutor executor) {
        this.scrapers = scrapers.stream().collect(Collectors.toMap(MarketScraper::getMarketSlug, Function.identity()));
        this.marketRepository = marketRepository;
        this.scrapeLogRepository = scrapeLogRepository;
        this.importService = importService;
        this.priceAlertService = priceAlertService;
        this.matchingService = matchingService;
        this.imageService = imageService;
        this.executor = executor;
    }

    public Set<String> getBusyMarkets() {
        return Collections.unmodifiableSet(busy);
    }

    public void scrapeAll(ScrapeTrigger trigger) {
        List<String> slugs = marketRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(Market::getSlug)
                .filter(scrapers::containsKey)
                .filter(busy::add)
                .toList();
        log.info("Scraping {} markets ({})", slugs.size(), trigger);
        for (String slug : slugs) {
            runLocked(slug, trigger);
        }
        afterScrape(true);
    }

    public List<String> triggerAsync(String marketSlug) {
        List<String> queued = new ArrayList<>();
        if ("all".equals(marketSlug)) {
            for (Market market : marketRepository.findByActiveTrueOrderByIdAsc()) {
                if (scrapers.containsKey(market.getSlug()) && busy.add(market.getSlug())) {
                    queued.add(market.getSlug());
                }
            }
            if (queued.isEmpty()) {
                throw ApiException.conflict("Сите маркети веќе се ажурираат");
            }
        } else {
            Market market = marketRepository.findBySlug(marketSlug)
                    .orElseThrow(() -> ApiException.notFound("Маркетот не е пронајден"));
            if (!scrapers.containsKey(market.getSlug())) {
                throw ApiException.badRequest("Нема скрепер за овој маркет");
            }
            if (!busy.add(market.getSlug())) {
                throw ApiException.conflict("Маркетот веќе се ажурира");
            }
            queued.add(market.getSlug());
        }
        executor.execute(() -> {
            for (String slug : queued) {
                runLocked(slug, ScrapeTrigger.MANUAL);
            }
            afterScrape(false);
        });
        return queued;
    }

    private void runLocked(String slug, ScrapeTrigger trigger) {
        try {
            Market market = marketRepository.findBySlug(slug).orElseThrow();
            runScrape(market, scrapers.get(slug), trigger);
        } catch (Exception e) {
            log.error("Scrape of {} could not be started", slug, e);
        } finally {
            busy.remove(slug);
        }
    }

    private void runScrape(Market market, MarketScraper scraper, ScrapeTrigger trigger) {
        ScrapeLog entry = new ScrapeLog();
        entry.setMarket(market);
        entry.setStartedAt(Instant.now());
        entry.setStatus(ScrapeStatus.RUNNING);
        entry.setTriggerType(trigger);
        entry = scrapeLogRepository.save(entry);
        log.info("Scrape of {} started ({})", market.getName(), trigger);

        try {
            var products = scraper.scrapeAll();
            entry.setProductsScraped(products.size());
            var result = importService.importProducts(market.getId(), products);
            entry.setProductsScraped(result.scraped());
            entry.setProductsCreated(result.newOffers());
            entry.setPricesChanged(result.priceChanges());
            entry.setStatus(ScrapeStatus.SUCCESS);
        } catch (Exception e) {
            log.error("Scrape of {} failed: {}", market.getName(), e.getMessage(), e);
            entry.setStatus(ScrapeStatus.FAILED);
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            entry.setErrorMessage(message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message);
        } finally {
            entry.setFinishedAt(Instant.now());
            scrapeLogRepository.save(entry);
            log.info("Scrape of {} finished: {} ({} products)", market.getName(), entry.getStatus(),
                    entry.getProductsScraped());
        }
    }

    private void afterScrape(boolean nightly) {
        try {
            matchingService.rematch(false);
        } catch (Exception e) {
            log.error("Product matching failed", e);
        }
        try {
            priceAlertService.checkAlerts();
        } catch (Exception e) {
            log.error("Price alert check failed", e);
        }
        if (nightly) {
            imageService.startNightlyBatch();
        }
    }
}
