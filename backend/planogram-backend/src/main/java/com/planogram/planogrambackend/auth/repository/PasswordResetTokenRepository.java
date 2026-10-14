package com.planogram.planogrambackend.auth.repository;

import com.planogram.planogrambackend.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);
    Optional<PasswordResetToken> findTopByUserUserIdOrderByRequestedAtDesc(String userId);
    List<PasswordResetToken> findAllByUserUserIdAndUsedAtIsNull(String userId);
}
