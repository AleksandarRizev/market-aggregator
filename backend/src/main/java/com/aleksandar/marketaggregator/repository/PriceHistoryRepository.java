package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.PriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {

    @Query("""
            select ph from PriceHistory ph
            join fetch ph.marketProduct mp
            join fetch mp.market
            where mp.product.id = :productId
            order by ph.recordedAt asc, ph.id asc
            """)
    List<PriceHistory> findByProductId(@Param("productId") Long productId);

    long countByRecordedAtAfter(Instant since);
}
