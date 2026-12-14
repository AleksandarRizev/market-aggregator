package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.PriceAlert;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

    @EntityGraph(attributePaths = {"product", "product.category", "market", "triggeredMarket"})
    List<PriceAlert> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<PriceAlert> findByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = {"product", "market", "user"})
    List<PriceAlert> findByActiveTrue();

    long countByActiveTrue();

    long countByUserIdAndSeenFalseAndTriggeredAtIsNotNull(Long userId);

    @Modifying
    @Query("update PriceAlert a set a.seen = true where a.user.id = :userId and a.triggeredAt is not null and a.seen = false")
    int markAllSeen(@Param("userId") Long userId);

    @Modifying
    @Query("update PriceAlert a set a.product.id = :targetId where a.product.id = :sourceId")
    int reassignProduct(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);
}
