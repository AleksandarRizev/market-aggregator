package com.aleksandar.marketaggregator.service;

import com.aleksandar.marketaggregator.dto.MarketDtos.MarketRef;
import com.aleksandar.marketaggregator.dto.ProductDtos.ProductSummary;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertDto;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertRequest;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.AlertUpdateRequest;
import com.aleksandar.marketaggregator.dto.UserFeatureDtos.NotificationSummary;
import com.aleksandar.marketaggregator.exception.ApiException;
import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import com.aleksandar.marketaggregator.model.PriceAlert;
import com.aleksandar.marketaggregator.model.Product;
import com.aleksandar.marketaggregator.repository.MarketRepository;
import com.aleksandar.marketaggregator.repository.PriceAlertRepository;
import com.aleksandar.marketaggregator.repository.ProductRepository;
import com.aleksandar.marketaggregator.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
public class PriceAlertService {

    private final PriceAlertRepository alertRepository;
    private final ProductRepository productRepository;
    private final MarketRepository marketRepository;
    private final UserRepository userRepository;
    private final ProductMapper mapper;

    public PriceAlertService(PriceAlertRepository alertRepository, ProductRepository productRepository,
                             MarketRepository marketRepository, UserRepository userRepository, ProductMapper mapper) {
        this.alertRepository = alertRepository;
        this.productRepository = productRepository;
        this.marketRepository = marketRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<AlertDto> list(Long userId) {
        List<PriceAlert> alerts = alertRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<Product> products = alerts.stream().map(PriceAlert::getProduct).distinct().toList();
        Map<Long, List<MarketProduct>> offers = mapper.loadAvailableOffers(products.stream().map(Product::getId).toList());
        Map<Long, ProductSummary> summaries = products.stream()
                .collect(Collectors.toMap(Product::getId,
                        p -> mapper.toSummary(p, offers.getOrDefault(p.getId(), List.of())),
                        (a, b) -> a));
        return alerts.stream()
                .map(a -> toDto(a, summaries.get(a.getProduct().getId()), offers.getOrDefault(a.getProduct().getId(), List.of())))
                .toList();
    }

    @Transactional
    public AlertDto create(Long userId, AlertRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> ApiException.notFound("Производот не е пронајден"));
        PriceAlert alert = new PriceAlert();
        alert.setUser(userRepository.getReferenceById(userId));
        alert.setProduct(product);
        alert.setMarket(resolveMarket(request.marketId()));
        alert.setTargetPrice(request.targetPrice());
        alertRepository.save(alert);
        evaluate(List.of(alert));
        return toDto(alert);
    }

    @Transactional
    public AlertDto update(Long userId, Long alertId, AlertUpdateRequest request) {
        PriceAlert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> ApiException.notFound("Известувањето не е пронајдено"));
        if (request.targetPrice() != null) {
            alert.setTargetPrice(request.targetPrice());
        }
        if (Boolean.TRUE.equals(request.anyMarket())) {
            alert.setMarket(null);
        } else if (request.marketId() != null) {
            alert.setMarket(resolveMarket(request.marketId()));
        }
        boolean reactivate = Boolean.TRUE.equals(request.active())
                || (request.active() == null && request.targetPrice() != null && alert.getTriggeredAt() != null);
        if (reactivate) {
            alert.setActive(true);
            alert.setTriggeredAt(null);
            alert.setTriggeredPrice(null);
            alert.setTriggeredMarket(null);
            alert.setSeen(false);
        } else if (Boolean.FALSE.equals(request.active())) {
            alert.setActive(false);
        }
        if (alert.isActive()) {
            evaluate(List.of(alert));
        }
        return toDto(alert);
    }

    @Transactional
    public void delete(Long userId, Long alertId) {
        PriceAlert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> ApiException.notFound("Известувањето не е пронајдено"));
        alertRepository.delete(alert);
    }

    @Transactional(readOnly = true)
    public NotificationSummary notifications(Long userId) {
        return new NotificationSummary(alertRepository.countByUserIdAndSeenFalseAndTriggeredAtIsNotNull(userId));
    }

    @Transactional
    public void markAllSeen(Long userId) {
        alertRepository.markAllSeen(userId);
    }

    @Transactional
    public int checkAlerts() {
        List<PriceAlert> active = alertRepository.findByActiveTrue();
        int triggered = evaluate(active);
        if (triggered > 0) {
            log.info("Price alert check: {} of {} active alerts triggered", triggered, active.size());
        }
        return triggered;
    }

    private int evaluate(List<PriceAlert> alerts) {
        if (alerts.isEmpty()) {
            return 0;
        }
        Map<Long, List<MarketProduct>> offers = mapper.loadAvailableOffers(
                alerts.stream().map(a -> a.getProduct().getId()).distinct().toList());
        int triggered = 0;
        Instant now = Instant.now();
        for (PriceAlert alert : alerts) {
            Optional<MarketProduct> best = bestOffer(alert, offers.getOrDefault(alert.getProduct().getId(), List.of()));
            if (best.isPresent() && best.get().getCurrentPrice().compareTo(alert.getTargetPrice()) <= 0) {
                alert.setActive(false);
                alert.setTriggeredAt(now);
                alert.setTriggeredPrice(best.get().getCurrentPrice());
                alert.setTriggeredMarket(best.get().getMarket());
                alert.setSeen(false);
                triggered++;
                log.info("Price alert #{} triggered for user {}: '{}' costs {} den. at {} (target {} den.)",
                        alert.getId(), alert.getUser().getId(), alert.getProduct().getName(),
                        best.get().getCurrentPrice(), best.get().getMarket().getName(), alert.getTargetPrice());
            }
        }
        return triggered;
    }

    private static Optional<MarketProduct> bestOffer(PriceAlert alert, List<MarketProduct> offers) {
        return offers.stream()
                .filter(mp -> alert.getMarket() == null || mp.getMarket().getId().equals(alert.getMarket().getId()))
                .min(Comparator.comparing(MarketProduct::getCurrentPrice));
    }

    private Market resolveMarket(Long marketId) {
        if (marketId == null) {
            return null;
        }
        return marketRepository.findById(marketId)
                .orElseThrow(() -> ApiException.notFound("Маркетот не е пронајден"));
    }

    private AlertDto toDto(PriceAlert alert) {
        Map<Long, List<MarketProduct>> offers = mapper.loadAvailableOffers(List.of(alert.getProduct().getId()));
        List<MarketProduct> productOffers = offers.getOrDefault(alert.getProduct().getId(), List.of());
        return toDto(alert, mapper.toSummary(alert.getProduct(), productOffers), productOffers);
    }

    private AlertDto toDto(PriceAlert alert, ProductSummary product, List<MarketProduct> offers) {
        var current = bestOffer(alert, offers).map(MarketProduct::getCurrentPrice).orElse(null);
        return new AlertDto(alert.getId(), product, MarketRef.of(alert.getMarket()), alert.getTargetPrice(), current,
                alert.isActive(), alert.getTriggeredAt(), alert.getTriggeredPrice(),
                MarketRef.of(alert.getTriggeredMarket()), alert.isSeen(), alert.getCreatedAt());
    }
}
