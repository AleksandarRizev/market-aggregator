package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.ScrapeLog;
import com.aleksandar.marketaggregator.model.ScrapeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface ScrapeLogRepository extends JpaRepository<ScrapeLog, Long> {

    @EntityGraph(attributePaths = "market")
    Page<ScrapeLog> findAllByOrderByStartedAtDesc(Pageable pageable);

    @EntityGraph(attributePaths = "market")
    Page<ScrapeLog> findByMarketSlugOrderByStartedAtDesc(String slug, Pageable pageable);

    @EntityGraph(attributePaths = "market")
    Optional<ScrapeLog> findFirstByMarketIdOrderByStartedAtDesc(Long marketId);

    Optional<ScrapeLog> findFirstByMarketIdAndStatusOrderByStartedAtDesc(Long marketId, ScrapeStatus status);

    boolean existsByStatus(ScrapeStatus status);

    @Query("select max(l.finishedAt) from ScrapeLog l where l.status = com.aleksandar.marketaggregator.model.ScrapeStatus.SUCCESS")
    Instant findLastSuccessfulFinish();

    @Modifying
    @Query("""
            update ScrapeLog l set l.status = com.aleksandar.marketaggregator.model.ScrapeStatus.FAILED,
                   l.finishedAt = :now, l.errorMessage = 'Прекинато - апликацијата беше рестартирана'
            where l.status = com.aleksandar.marketaggregator.model.ScrapeStatus.RUNNING
            """)
    int failInterruptedRuns(@Param("now") Instant now);
}
