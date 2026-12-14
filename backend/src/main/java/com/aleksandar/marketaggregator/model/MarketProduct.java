package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "market_products")
@Getter
@Setter
@NoArgsConstructor
public class MarketProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "market_products_seq")
    @SequenceGenerator(name = "market_products_seq", sequenceName = "market_products_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "market_id", nullable = false)
    private Market market;

    @Column(nullable = false, length = 450)
    private String externalId;

    @Column(nullable = false, length = 450)
    private String marketProductName;

    private String rawCategory;

    private String unit;

    private String unitPriceText;

    @Column(nullable = false)
    private BigDecimal currentPrice;

    private BigDecimal previousPrice;

    private BigDecimal regularPrice;

    private Integer discountPercent;

    private String promoLabel;

    private LocalDate promoEndsOn;

    private Instant priceChangedAt;

    private Instant lastScrapedAt;

    @Column(name = "is_available", nullable = false)
    private boolean available = true;

    public boolean isOnPromotion() {
        return regularPrice != null && regularPrice.compareTo(currentPrice) > 0;
    }
}
