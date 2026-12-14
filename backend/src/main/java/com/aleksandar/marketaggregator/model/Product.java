package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import com.aleksandar.marketaggregator.util.SearchText;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "products_seq")
    @SequenceGenerator(name = "products_seq", sequenceName = "products_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false, length = 400)
    private String name;

    @Column(nullable = false, unique = true, length = 450)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String brand;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    private String imageUrl;

    private String barcode;

    private String matchKey;

    private String quantity;

    private BigDecimal minPrice;

    private BigDecimal maxPrice;

    @Column(nullable = false)
    private int offerCount;

    private Integer maxDiscount;

    @Column(insertable = false, updatable = false)
    private BigDecimal savings;

    @Column(nullable = false)
    private boolean categoryLocked;

    @Column(nullable = false)
    private boolean nameLocked;

    @Column(length = 20)
    private String imageSource;

    @Column(nullable = false)
    private boolean matchLocked;

    @Column(columnDefinition = "TEXT")
    private String searchKey;

    @OneToMany(mappedBy = "product")
    private List<MarketProduct> marketProducts = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        searchKey = SearchText.key(name);
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
        searchKey = SearchText.key(name);
    }
}
