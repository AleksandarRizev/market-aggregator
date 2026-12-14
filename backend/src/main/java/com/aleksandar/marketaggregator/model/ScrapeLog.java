package com.aleksandar.marketaggregator.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "scrape_logs")
@Getter
@Setter
@NoArgsConstructor
public class ScrapeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "scrape_logs_seq")
    @SequenceGenerator(name = "scrape_logs_seq", sequenceName = "scrape_logs_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "market_id", nullable = false)
    private Market market;

    @Column(nullable = false)
    private Instant startedAt;

    private Instant finishedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ScrapeStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 20)
    private ScrapeTrigger triggerType;

    @Column(nullable = false)
    private int productsScraped;

    @Column(nullable = false)
    private int productsCreated;

    @Column(nullable = false)
    private int pricesChanged;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;
}
