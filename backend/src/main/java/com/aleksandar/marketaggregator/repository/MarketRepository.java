package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Market;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MarketRepository extends JpaRepository<Market, Long> {

    Optional<Market> findBySlug(String slug);

    List<Market> findAllByOrderByIdAsc();

    List<Market> findByActiveTrueOrderByIdAsc();

    long countByActiveTrue();
}
