package com.dev.backend.repository;

import com.dev.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Thu hồi mọi refresh token còn hiệu lực của 1 người dùng. Trả về số bản ghi bị thu hồi. */
    @Modifying
    @Query("update RefreshToken r set r.revokedAt = :now where r.nguoiDung.id = :userId and r.revokedAt is null")
    int revokeAllByUserId(@Param("userId") String userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from RefreshToken r where r.expiresAt < :before")
    int deleteExpired(@Param("before") LocalDateTime before);
}
