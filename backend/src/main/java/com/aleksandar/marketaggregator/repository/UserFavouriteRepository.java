package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.UserFavourite;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserFavouriteRepository extends JpaRepository<UserFavourite, Long> {

    @EntityGraph(attributePaths = {"product", "product.category"})
    List<UserFavourite> findByUserIdOrderByAddedAtDesc(Long userId);

    @Query("select f.product.id from UserFavourite f where f.user.id = :userId")
    List<Long> findProductIdsByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndProductId(Long userId, Long productId);

    @Modifying
    @Query("delete from UserFavourite f where f.user.id = :userId and f.product.id = :productId")
    int deleteByUserIdAndProductId(@Param("userId") Long userId, @Param("productId") Long productId);

    @Modifying
    @Query(value = """
            UPDATE user_favourites f SET product_id = :targetId
            WHERE f.product_id = :sourceId
              AND NOT EXISTS (SELECT 1 FROM user_favourites x WHERE x.user_id = f.user_id AND x.product_id = :targetId)
            """, nativeQuery = true)
    int reassignProduct(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);
}
