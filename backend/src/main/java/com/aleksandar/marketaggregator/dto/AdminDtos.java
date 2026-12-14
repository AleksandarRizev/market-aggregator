package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.model.ScrapeLog;
import com.aleksandar.marketaggregator.model.ScrapeStatus;
import com.aleksandar.marketaggregator.model.ScrapeTrigger;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record ScrapeLogDto(Long id,
                               MarketRef market,
                               Instant startedAt,
                               Instant finishedAt,
                               Long durationMs,
                               ScrapeStatus status,
                               ScrapeTrigger triggerType,
                               int productsScraped,
                               int productsCreated,
                               int pricesChanged,
                               String errorMessage) {

        public static ScrapeLogDto of(ScrapeLog log) {
            Long duration = log.getFinishedAt() == null ? null
                    : Duration.between(log.getStartedAt(), log.getFinishedAt()).toMillis();
            return new ScrapeLogDto(log.getId(), MarketRef.of(log.getMarket()), log.getStartedAt(), log.getFinishedAt(),
                    duration, log.getStatus(), log.getTriggerType(), log.getProductsScraped(),
                    log.getProductsCreated(), log.getPricesChanged(), log.getErrorMessage());
        }
    }

    public record MarketStatus(MarketRef market,
                               long offerCount,
                               boolean running,
                               ScrapeLogDto lastRun,
                               Instant lastSuccessAt) {
    }

    public record AdminStats(long totalProducts,
                             long comparableProducts,
                             long totalOffers,
                             long promotions,
                             long totalUsers,
                             long activeAlerts,
                             long priceChangesLast24h,
                             long uncategorizedProducts,
                             boolean scrapeRunning,
                             List<MarketStatus> markets) {
    }

    public record ProductUpdateRequest(@Size(max = 400) String name,
                                       @Size(max = 150) String brand,
                                       @Size(max = 1000) String imageUrl,
                                       @Size(max = 5000) String description,
                                       @Size(max = 50) String barcode,
                                       Long categoryId) {
    }

    public record MergeRequest(@NotNull(message = "Изберете производ") Long sourceProductId) {
    }

    public record ScrapeTriggerResponse(String message, List<String> markets) {
    }

    public record ReclassifyResponse(int updatedProducts) {
    }
}
