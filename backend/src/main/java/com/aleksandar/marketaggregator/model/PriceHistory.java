package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "price_history")
@Getter
@Setter
@NoArgsConstructor
public class PriceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "price_history_seq")
    @SequenceGenerator(name = "price_history_seq", sequenceName = "price_history_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "market_product_id", nullable = false)
    private MarketProduct marketProduct;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private Instant recordedAt;

    public PriceHistory(MarketProduct marketProduct, BigDecimal price, Instant recordedAt) {
        this.marketProduct = marketProduct;
        this.price = price;
        this.recordedAt = recordedAt;
    }
}
