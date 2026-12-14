package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_favourites")
@Getter
@Setter
@NoArgsConstructor
public class UserFavourite {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "user_favourites_seq")
    @SequenceGenerator(name = "user_favourites_seq", sequenceName = "user_favourites_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Instant addedAt;

    public UserFavourite(User user, Product product) {
        this.user = user;
        this.product = product;
        this.addedAt = Instant.now();
    }
}
