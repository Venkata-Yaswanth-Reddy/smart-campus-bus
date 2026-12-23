package com.campusbus.auth;

import com.campusbus.common.entity.OtpToken;
import com.campusbus.common.enums.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {

    Optional<OtpToken> findTopByUserIdAndPurposeOrderByCreatedAtDesc(Long userId, OtpPurpose purpose);

    Optional<OtpToken> findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(Long userId, OtpPurpose purpose);

    @Modifying
    @Query("""
        UPDATE OtpToken o
        SET o.used = true
        WHERE o.user.id = :userId
          AND o.purpose = :purpose
          AND o.used = false
        """)
    int invalidateActiveTokens(@Param("userId") Long userId, @Param("purpose") OtpPurpose purpose);
}