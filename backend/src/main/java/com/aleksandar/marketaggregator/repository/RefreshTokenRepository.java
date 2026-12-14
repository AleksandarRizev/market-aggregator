package com.aleksandar.marketaggregator.repository;

import com.aleksandar.marketaggregator.model.RefreshToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from RefreshToken t where t.expiresAt < :now or t.revoked = true")
    int deleteExpiredOrRevoked(@Param("now") Instant now);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.user.id = :userId")
    int revokeAllForUser(@Param("userId") Long userId);
}
