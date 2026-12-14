package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Market;
import com.aleksandar.marketaggregator.model.MarketProduct;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface MarketProductRepository extends JpaRepository<MarketProduct, Long> {

    List<MarketProduct> findByMarket(Market market);

    @Query("select mp from MarketProduct mp join fetch mp.market where mp.product.id = :productId order by mp.available desc, mp.currentPrice asc")
    List<MarketProduct> findOffersForProduct(@Param("productId") Long productId);

    @Query("select mp from MarketProduct mp join fetch mp.market where mp.product.id in :productIds")
    List<MarketProduct> findOffersForProducts(@Param("productIds") Collection<Long> productIds);

    @Query("select mp.product.id, mp.market.id from MarketProduct mp")
    List<Object[]> findAllProductMarketPairs();

    @Query("""
            select mp from MarketProduct mp
            join fetch mp.product p
            join fetch mp.market m
            where mp.available = true
              and mp.previousPrice is not null
              and mp.currentPrice < mp.previousPrice
              and mp.priceChangedAt >= :since
              and p.offerCount >= :minMarkets
            order by (mp.previousPrice - mp.currentPrice) / mp.previousPrice desc, mp.id
            """)
    List<MarketProduct> findPriceDrops(@Param("since") Instant since, @Param("minMarkets") int minMarkets,
                                       Pageable pageable);

    @Modifying
    @Query("""
            update MarketProduct mp set mp.available = false
            where mp.market = :market and mp.available = true
              and (mp.lastScrapedAt is null or mp.lastScrapedAt < :runStartedAt)
            """)
    int markMissingAsUnavailable(@Param("market") Market market, @Param("runStartedAt") Instant runStartedAt);

    @Query("select mp.market.id, count(mp) from MarketProduct mp where mp.available = true group by mp.market.id")
    List<Object[]> countAvailablePerMarket();

    @Query("""
            select mp.market.id, count(mp) from MarketProduct mp
            where mp.available = true and mp.product.offerCount >= :minMarkets
            group by mp.market.id
            """)
    List<Object[]> countListedPerMarket(@Param("minMarkets") int minMarkets);

    @Query("""
            select mp.market.id, count(mp) from MarketProduct mp
            where mp.available = true and mp.discountPercent is not null and mp.product.offerCount >= :minMarkets
            group by mp.market.id
            """)
    List<Object[]> countPromotionsPerMarket(@Param("minMarkets") int minMarkets);

    @Query("select count(mp) from MarketProduct mp where mp.available = true and mp.product.offerCount >= :minMarkets")
    long countListedOffers(@Param("minMarkets") int minMarkets);

    @Query("""
            select count(mp) from MarketProduct mp
            where mp.available = true and mp.discountPercent is not null and mp.product.offerCount >= :minMarkets
            """)
    long countListedPromotions(@Param("minMarkets") int minMarkets);

    @Query("""
            select p.id, mp.market.id, mp.marketProductName, mp.unitPriceText, mp.currentPrice,
                   c.id, parent.id, p.nameLocked, p.matchLocked, mp.regularPrice, mp.id
            from MarketProduct mp
            join mp.product p
            left join p.category c
            left join c.parent parent
            order by p.id, mp.id
            """)
    List<Object[]> findMatchingInput();

    @Modifying
    @Query(value = "UPDATE market_products SET product_id = :targetId WHERE product_id = :sourceId", nativeQuery = true)
    int reassignProduct(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Query("select mp.product.id, mp.rawCategory, mp.marketProductName from MarketProduct mp order by mp.id")
    List<Object[]> findClassificationInput();

    @Query("select mp.marketProductName from MarketProduct mp where mp.product.id = :productId")
    List<String> findNamesByProductId(@Param("productId") Long productId);

    long countByAvailableTrue();

    long countByPriceChangedAtAfterAndPreviousPriceIsNotNull(Instant since);

    long countByAvailableTrueAndDiscountPercentIsNotNull();
}
