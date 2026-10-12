package com.planogram.planogrambackend.auth.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AuthResponse {
    private String accessToken;
    private String username;
    private String role;
    private String orgId;
}

