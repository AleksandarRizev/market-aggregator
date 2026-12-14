package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketComparison;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketItem;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketLine;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.BasketRequest;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.MarketBasket;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.SplitLine;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BasketService {

    private final ProductRepository productRepository;
    private final MarketRepository marketRepository;
    private final ProductMapper mapper;

    public BasketService(ProductRepository productRepository, MarketRepository marketRepository, ProductMapper mapper) {
        this.productRepository = productRepository;
        this.marketRepository = marketRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public BasketComparison compare(BasketRequest request) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (BasketItem item : request.items()) {
            quantities.merge(item.productId(), Math.max(1, item.quantity()), Integer::sum);
        }
        List<Product> products = productRepository.findAllById(quantities.keySet());
        Map<Long, List<MarketProduct>> offers = mapper.loadAvailableOffers(quantities.keySet());

        List<MarketBasket> baskets = new ArrayList<>();
        for (Market market : marketRepository.findByActiveTrueOrderByIdAsc()) {
            List<BasketLine> lines = new ArrayList<>();
            List<Long> missing = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;
            for (var entry : quantities.entrySet()) {
                MarketProduct offer = offers.getOrDefault(entry.getKey(), List.of()).stream()
                        .filter(mp -> mp.getMarket().getId().equals(market.getId()))
                        .findFirst()
                        .orElse(null);
                if (offer == null) {
                    missing.add(entry.getKey());
                    continue;
                }
                BigDecimal lineTotal = offer.getCurrentPrice().multiply(BigDecimal.valueOf(entry.getValue()));
                total = total.add(lineTotal);
                lines.add(new BasketLine(entry.getKey(), entry.getValue(), offer.getCurrentPrice(), lineTotal));
            }
            baskets.add(new MarketBasket(MarketRef.of(market), total, lines.size(), missing.size(), missing.isEmpty(),
                    lines, missing));
        }
        baskets.sort(Comparator.comparing(MarketBasket::missingItems).thenComparing(MarketBasket::total));

        Long cheapestComplete = baskets.stream()
                .filter(MarketBasket::complete)
                .min(Comparator.comparing(MarketBasket::total))
                .map(b -> b.market().id())
                .orElse(null);

        List<SplitLine> split = new ArrayList<>();
        List<Long> unavailable = new ArrayList<>();
        BigDecimal splitTotal = BigDecimal.ZERO;
        for (var entry : quantities.entrySet()) {
            MarketProduct cheapest = offers.getOrDefault(entry.getKey(), List.of()).stream()
                    .min(Comparator.comparing(MarketProduct::getCurrentPrice))
                    .orElse(null);
            if (cheapest == null) {
                unavailable.add(entry.getKey());
                continue;
            }
            BigDecimal lineTotal = cheapest.getCurrentPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            splitTotal = splitTotal.add(lineTotal);
            split.add(new SplitLine(entry.getKey(), entry.getValue(), MarketRef.of(cheapest.getMarket()),
                    cheapest.getCurrentPrice(), lineTotal));
        }

        return new BasketComparison(quantities.size(), baskets, cheapestComplete, splitTotal, split, unavailable,
                products.stream().map(p -> mapper.toSummary(p, offers.getOrDefault(p.getId(), List.of()))).toList());
    }
}
