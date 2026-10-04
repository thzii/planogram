package com.planogram.planogrambackend.auth.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserResponse {

    private String userId;

    private String orgId;

    private String role;

    private String username;

    private String fullName;

    private String email;

    private String phone;

    private LocalDateTime lastLoginAt;

    private Boolean isActive;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}