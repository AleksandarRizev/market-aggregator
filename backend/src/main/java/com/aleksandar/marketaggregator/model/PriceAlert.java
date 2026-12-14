package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "price_alerts")
@Getter
@Setter
@NoArgsConstructor
public class PriceAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "price_alerts_seq")
    @SequenceGenerator(name = "price_alerts_seq", sequenceName = "price_alerts_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "market_id")
    private Market market;

    @Column(nullable = false)
    private BigDecimal targetPrice;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    private Instant triggeredAt;

    private BigDecimal triggeredPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "triggered_market_id")
    private Market triggeredMarket;

    @Column(nullable = false)
    private boolean seen;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
