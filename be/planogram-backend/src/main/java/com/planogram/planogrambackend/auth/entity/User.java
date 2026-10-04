package com.planogram.planogrambackend.auth.entity;

import com.planogram.planogrambackend.common.entity.BaseEntity;import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "`USER`")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User extends BaseEntity {

    @Id
    @Column(name = "UserID", length = 36)
    private String userId;

    @Column(name = "Role", nullable = false, length = 50)
    private String role;

    @Column(name = "Username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "PasswordHash", nullable = false)
    private String passwordHash;

    @Column(name = "FullName", nullable = false)
    private String fullName;

    @Column(name = "Email", nullable = false, unique = true)
    private String email;

    @Column(name = "Phone", length = 50)
    private String phone;

    @Column(name = "LastLoginAt")
    private LocalDateTime lastLoginAt;

    @Column(name = "IsActive", nullable = false)
    private Boolean isActive = true;

    @Column(name = "RefreshToken")
    private String refreshToken;

    @Column(name = "RefreshTokenExpiry")
    private LocalDateTime refreshTokenExpiry;
}


