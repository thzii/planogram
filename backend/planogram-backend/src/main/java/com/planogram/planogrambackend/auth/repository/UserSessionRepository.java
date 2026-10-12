package com.planogram.planogrambackend.auth.repository;

import com.planogram.planogrambackend.auth.entity.UserSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from UserSession session join fetch session.user "
            + "where session.refreshTokenHash = :refreshTokenHash")
    Optional<UserSession> findByRefreshTokenHashForUpdate(
            @Param("refreshTokenHash") String refreshTokenHash);

    List<UserSession> findAllByUserUserIdOrderByCreatedAtDesc(String userId);
}
