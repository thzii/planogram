package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.dto.response.AuthResponse;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {

    AuthResponse login(
            LoginRequest request,
            HttpServletResponse response,
            String deviceInfo
    );

    AuthResponse refreshToken(
            String refreshToken,
            HttpServletResponse response
    );

    void logout(
            String refreshToken,
            HttpServletResponse response
    );
}
