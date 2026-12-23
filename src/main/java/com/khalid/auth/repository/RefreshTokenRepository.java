package com.khalid.auth.repository;

import com.khalid.auth.domain.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
                update RefreshToken t
                set t.revokedAt = :now, t.replacedBy = :replacedBy
                where t.id = :id
                    and t.revokedAt is null
            """)
    int revokeIfActive(
            @Param("id") UUID id,
            @Param("now") Instant now,
            @Param("replacedBy") UUID replacedBy);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
                update RefreshToken t
                set t.revokedAt = :now
                where t.userId = :userId
                and t.revokedAt is null
            """)
    int revokeAllActive(
            @Param("userId") UUID userId,
            @Param("now") Instant now);
}
