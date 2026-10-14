package com.planogram.planogrambackend.auth.controller;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.dto.response.AuthResponse;
import com.planogram.planogrambackend.auth.dto.response.UserResponse;
import com.planogram.planogrambackend.auth.service.AuthService;
import com.planogram.planogrambackend.auth.service.UserService;
import com.planogram.planogrambackend.auth.dto.request.UpdateProfileRequest;
import com.planogram.planogrambackend.auth.dto.request.ChangePasswordRequest;
import com.planogram.planogrambackend.auth.dto.request.ForgotPasswordRequest;
import com.planogram.planogrambackend.auth.dto.request.ResetPasswordRequest;
import com.planogram.planogrambackend.auth.service.PasswordResetService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    private final UserService userService;

    private final PasswordResetService passwordResetService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @RequestBody LoginRequest request,
            HttpServletResponse response,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                authService.login(
                        request,
                        response,
                        httpRequest.getHeader("User-Agent")
                )
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(
                    value = "refreshToken",
                    required = false
            ) String refreshToken,
            HttpServletResponse response
    ) {
        return ResponseEntity.ok(
                authService.refreshToken(
                        refreshToken,
                        response
                )
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(
                    value = "refreshToken",
                    required = false
            ) String refreshToken,
            HttpServletResponse response
    ) {
        authService.logout(
                refreshToken,
                response
        );

        return ResponseEntity
                .noContent()
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser() {

        return ResponseEntity.ok(
                userService.getCurrentUser()
        );
    }

    @PutMapping("/profile")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateCurrentProfile(request));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changeCurrentPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }
}
