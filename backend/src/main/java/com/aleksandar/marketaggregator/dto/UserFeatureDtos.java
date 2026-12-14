package com.aleksandar.marketaggregator.dto;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class UserFeatureDtos {

    private UserFeatureDtos() {
    }

    public record FavouriteDto(ProductSummary product, Instant addedAt) {
    }

    public record AlertRequest(
            @NotNull(message = "Изберете производ") Long productId,
            Long marketId,
            @NotNull(message = "Внесете целна цена")
            @DecimalMin(value = "0.01", message = "Цената мора да биде поголема од 0")
            @DecimalMax(value = "1000000", message = "Цената е превисока")
            BigDecimal targetPrice) {
    }

    public record AlertUpdateRequest(
            @DecimalMin(value = "0.01", message = "Цената мора да биде поголема од 0")
            @DecimalMax(value = "1000000", message = "Цената е превисока")
            BigDecimal targetPrice,
            Long marketId,
            Boolean anyMarket,
            Boolean active) {
    }

    public record AlertDto(Long id,
                           ProductSummary product,
                           MarketRef market,
                           BigDecimal targetPrice,
                           BigDecimal currentPrice,
                           boolean active,
                           Instant triggeredAt,
                           BigDecimal triggeredPrice,
                           MarketRef triggeredMarket,
                           boolean seen,
                           Instant createdAt) {
    }

    public record NotificationSummary(long unseenTriggeredAlerts) {
    }

    public record BasketItem(@NotNull Long productId, @Min(1) @Max(99) int quantity) {
    }

    public record BasketRequest(@NotEmpty(message = "Листата е празна") @Size(max = 100) List<@Valid BasketItem> items) {
    }

    public record BasketLine(Long productId, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public record MarketBasket(MarketRef market,
                               BigDecimal total,
                               int availableItems,
                               int missingItems,
                               boolean complete,
                               List<BasketLine> lines,
                               List<Long> missingProductIds) {
    }

    public record SplitLine(Long productId, int quantity, MarketRef market, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public record BasketComparison(int itemCount,
                                   List<MarketBasket> markets,
                                   Long cheapestCompleteMarketId,
                                   BigDecimal splitTotal,
                                   List<SplitLine> splitLines,
                                   List<Long> unavailableProductIds,
                                   List<ProductSummary> products) {
    }
}
