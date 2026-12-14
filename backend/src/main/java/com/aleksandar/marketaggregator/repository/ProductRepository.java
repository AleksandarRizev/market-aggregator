package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Product;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, ProductSearchRepository {

    @EntityGraph(attributePaths = {"category", "category.parent"})
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findWithCategoryById(@Param("id") Long id);

    @Query("select p.id, p.matchKey from Product p where p.matchKey is not null")
    List<Object[]> findAllMatchKeys();

    @Query("select p.slug from Product p")
    List<String> findAllSlugs();

    @EntityGraph(attributePaths = {"category"})
    @Query("select p from Product p where p.offerCount >= :minMarkets order by p.createdAt desc, p.id desc")
    List<Product> findRecent(@Param("minMarkets") int minMarkets, Pageable pageable);

    @EntityGraph(attributePaths = {"category"})
    @Query("""
            select p from Product p
            where p.category.id = :categoryId and p.id <> :excludeId and p.offerCount >= :minMarkets
            order by p.offerCount desc, p.savings desc nulls last, p.id
            """)
    List<Product> findRelated(@Param("categoryId") Long categoryId,
                              @Param("excludeId") Long excludeId,
                              @Param("minMarkets") int minMarkets,
                              Pageable pageable);

    long countByOfferCountGreaterThan(int offerCount);

    long countByOfferCountGreaterThanEqual(int offerCount);

    @Query("""
            select p.id, p.name from Product p
            where p.offerCount >= :minMarkets and p.imageUrl is null
            order by p.offerCount desc, p.savings desc nulls last, p.id
            """)
    List<Object[]> findListedWithoutImage(@Param("minMarkets") int minMarkets, Pageable pageable);

    @Query("select count(p) from Product p where p.offerCount >= :minMarkets and p.imageUrl is not null")
    long countListedWithImage(@Param("minMarkets") int minMarkets);

    @Query("select count(p) from Product p where p.offerCount >= :minMarkets and p.imageUrl is null")
    long countListedWithoutImage(@Param("minMarkets") int minMarkets);

    @Transactional
    @Modifying
    @Query(value = "UPDATE products SET image_url = :url, image_source = 'AUTO' WHERE id = :id AND image_url IS NULL",
            nativeQuery = true)
    int setAutoImage(@Param("id") Long id, @Param("url") String url);

    long countByCategorySlug(String slug);

    @Modifying
    @Query(value = """
            UPDATE products p
            SET min_price = s.min_price,
                max_price = s.max_price,
                offer_count = s.cnt,
                max_discount = s.max_discount
            FROM (
                SELECT pr.id,
                       MIN(mp.current_price)    AS min_price,
                       MAX(mp.current_price)    AS max_price,
                       COUNT(mp.id)             AS cnt,
                       MAX(mp.discount_percent) AS max_discount
                FROM products pr
                LEFT JOIN market_products mp ON mp.product_id = pr.id AND mp.is_available
                GROUP BY pr.id
            ) s
            WHERE p.id = s.id
              AND (p.min_price IS DISTINCT FROM s.min_price
                OR p.max_price IS DISTINCT FROM s.max_price
                OR p.offer_count <> s.cnt
                OR p.max_discount IS DISTINCT FROM s.max_discount)
            """, nativeQuery = true)
    int refreshPriceAggregates();

    @Modifying
    @Query(value = """
            UPDATE products t
            SET image_url = COALESCE(t.image_url, s.image_url),
                image_source = CASE WHEN t.image_url IS NULL THEN s.image_source ELSE t.image_source END,
                brand = COALESCE(t.brand, s.brand),
                category_id = CASE WHEN s.category_locked AND NOT t.category_locked THEN s.category_id ELSE t.category_id END,
                category_locked = t.category_locked OR s.category_locked
            FROM products s
            WHERE t.id = :targetId AND s.id = :sourceId
            """, nativeQuery = true)
    int inheritCuratedFields(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying
    @Query(value = """
            UPDATE products SET name = :name, search_key = :searchKey, quantity = COALESCE(quantity, :quantity),
                                updated_at = now()
            WHERE id = :id AND NOT name_locked
            """, nativeQuery = true)
    int updateMatchedName(@Param("id") Long id, @Param("name") String name, @Param("searchKey") String searchKey,
                          @Param("quantity") String quantity);

    @Modifying
    @Query(value = """
            DELETE FROM products p
            WHERE NOT EXISTS (SELECT 1 FROM market_products mp WHERE mp.product_id = p.id)
              AND NOT EXISTS (SELECT 1 FROM user_favourites f WHERE f.product_id = p.id)
              AND NOT EXISTS (SELECT 1 FROM price_alerts a WHERE a.product_id = p.id)
            """, nativeQuery = true)
    int deleteOrphans();
}
