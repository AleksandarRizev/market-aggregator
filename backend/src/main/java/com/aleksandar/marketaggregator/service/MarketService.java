package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketDto;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.ScrapeLog;
import com.aleksandar.marketaggregator.model.ScrapeStatus;
import com.aleksandar.marketaggregator.repository.MarketProductRepository;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.ScrapeLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class MarketService {

    private final MarketRepository marketRepository;
    private final MarketProductRepository marketProductRepository;
    private final ScrapeLogRepository scrapeLogRepository;
    private final CatalogPolicy catalog;

    public MarketService(MarketRepository marketRepository, MarketProductRepository marketProductRepository,
                         ScrapeLogRepository scrapeLogRepository, CatalogPolicy catalog) {
        this.marketRepository = marketRepository;
        this.marketProductRepository = marketProductRepository;
        this.scrapeLogRepository = scrapeLogRepository;
        this.catalog = catalog;
    }

    public List<MarketDto> getAll() {
        Map<Long, Long> products = toMap(marketProductRepository.countListedPerMarket(catalog.minMarkets()));
        Map<Long, Long> promotions = toMap(marketProductRepository.countPromotionsPerMarket(catalog.minMarkets()));
        return marketRepository.findAllByOrderByIdAsc().stream()
                .map(m -> toDto(m, products.getOrDefault(m.getId(), 0L), promotions.getOrDefault(m.getId(), 0L)))
                .toList();
    }

    public MarketDto get(String idOrSlug) {
        Market market = resolve(idOrSlug);
        return getAll().stream()
                .filter(m -> m.id().equals(market.getId()))
                .findFirst()
                .orElseThrow();
    }

    public Market resolve(String idOrSlug) {
        if (idOrSlug != null && idOrSlug.chars().allMatch(Character::isDigit) && !idOrSlug.isEmpty()) {
            return marketRepository.findById(Long.valueOf(idOrSlug))
                    .orElseThrow(() -> ApiException.notFound("Маркетот не е пронајден"));
        }
        return marketRepository.findBySlug(idOrSlug)
                .orElseThrow(() -> ApiException.notFound("Маркетот не е пронајден"));
    }

    private MarketDto toDto(Market m, long productCount, long promotionCount) {
        var lastUpdated = scrapeLogRepository
                .findFirstByMarketIdAndStatusOrderByStartedAtDesc(m.getId(), ScrapeStatus.SUCCESS)
                .map(ScrapeLog::getFinishedAt)
                .orElse(null);
        return new MarketDto(m.getId(), m.getName(), m.getSlug(), m.getLogoUrl(), m.getWebsiteUrl(),
                m.getBrandColor(), m.isActive(), productCount, promotionCount, lastUpdated);
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }
}
