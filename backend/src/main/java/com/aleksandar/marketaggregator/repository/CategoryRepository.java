package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findBySlug(String slug);

    @Query("select c from Category c left join fetch c.parent order by c.displayOrder")
    List<Category> findAllWithParent();

    @Query("""
            select p.category.id, count(p) from Product p
            where p.offerCount >= :minMarkets and p.category is not null
            group by p.category.id
            """)
    List<Object[]> countProductsPerCategory(@org.springframework.data.repository.query.Param("minMarkets") int minMarkets);
}
