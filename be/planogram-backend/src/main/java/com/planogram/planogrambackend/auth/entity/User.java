package com.planogram.planogrambackend.auth.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "`user`")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User extends BaseEntity {

    @Id
    @Column(name = "UserID", nullable = false, length = 64)
    private String userId;

    // Nullable only for SYSTEM_ADMIN, as defined by the canonical schema.
    @Column(name = "OrgID", length = 64)
    private String orgId;

    @Enumerated(EnumType.STRING)
    @Column(name = "Role", nullable = false)
    private UserRole role;

    @Column(name = "Username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "PasswordHash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "FullName", nullable = false, length = 200)
    private String fullName;

    @Column(name = "Email", length = 255)
    private String email;

    @Column(name = "Phone", length = 30)
    private String phone;

    @Column(name = "LastLoginAt")
    private LocalDateTime lastLoginAt;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "CreatedBy", length = 64)
    private String createdBy;

    @Column(name = "UpdatedBy", length = 64)
    private String updatedBy;

    /** Compatibility state only. Persistence moves to user_session in P0-005. */
    @Transient
    private String refreshToken;

    /** Compatibility state only. Persistence moves to user_session in P0-005. */
    @Transient
    private LocalDateTime refreshTokenExpiry;

    public void setRole(String role) {
        this.role = role == null ? null : UserRole.valueOf(role.trim().toUpperCase());
    }
}


