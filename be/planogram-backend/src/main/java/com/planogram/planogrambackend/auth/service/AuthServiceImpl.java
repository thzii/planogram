package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.LoginRequest;
import com.planogram.planogrambackend.auth.dto.response.AuthResponse;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.security.JwtUtil;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int REFRESH_TOKEN_EXPIRATION_DAYS = 7;

    private static final String REFRESH_COOKIE_NAME = "refreshToken";

    private final AuthenticationManager authenticationManager;

    private final JwtUtil jwtUtil;

    private final UserRepository userRepository;

    @Override
    public AuthResponse login(
            LoginRequest request,
            HttpServletResponse response
    ) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        User user = userRepository
                .findByUsernameBypassTenant(
                        request.getUsername()
                )
                .orElseThrow(() ->
                        new RuntimeException(
                                "User not found"
                        )
                );

        String accessToken =
                jwtUtil.generateToken(
                        user.getUsername(),
                        user.getOrgId(),
                        user.getRole().name()
                );

        String refreshToken =
                generateRefreshToken();

        user.setRefreshToken(
                refreshToken
        );

        user.setRefreshTokenExpiry(
                LocalDateTime.now()
                        .plusDays(
                                REFRESH_TOKEN_EXPIRATION_DAYS
                        )
        );

        user.setLastLoginAt(
                LocalDateTime.now()
        );

        userRepository.save(user);

        setRefreshTokenCookie(
                response,
                refreshToken
        );

        return new AuthResponse(
                accessToken,
                user.getUsername(),
                user.getRole().name(),
                user.getOrgId()
        );
    }

    @Override
    public AuthResponse refreshToken(
            String refreshToken,
            HttpServletResponse response
    ) {

        if (refreshToken == null
                || refreshToken.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Refresh token is missing"
            );
        }

        User user = userRepository
                .findByRefreshTokenBypassTenant(
                        refreshToken
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Invalid refresh token"
                        )
                );

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            user.setRefreshToken(null);
            user.setRefreshTokenExpiry(null);
            userRepository.save(user);
            clearRefreshTokenCookie(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid");
        }

        if (user.getRefreshTokenExpiry() == null
                || user.getRefreshTokenExpiry()
                .isBefore(
                        LocalDateTime.now()
                )) {

            user.setRefreshToken(null);

            user.setRefreshTokenExpiry(null);

            userRepository.save(user);

            clearRefreshTokenCookie(response);

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Refresh token expired"
            );
        }

        String newAccessToken =
                jwtUtil.generateToken(
                        user.getUsername(),
                        user.getOrgId(),
                        user.getRole().name()
                );

        /*
         * Rotate refresh token.
         */
        String newRefreshToken =
                generateRefreshToken();

        user.setRefreshToken(
                newRefreshToken
        );

        user.setRefreshTokenExpiry(
                LocalDateTime.now()
                        .plusDays(
                                REFRESH_TOKEN_EXPIRATION_DAYS
                        )
        );

        userRepository.save(user);

        setRefreshTokenCookie(
                response,
                newRefreshToken
        );

        return new AuthResponse(
                newAccessToken,
                user.getUsername(),
                user.getRole().name(),
                user.getOrgId()
        );
    }

    @Override
    public void logout(
            String refreshToken,
            HttpServletResponse response
    ) {

        if (refreshToken != null
                && !refreshToken.isBlank()) {

            userRepository
                    .findByRefreshTokenBypassTenant(
                            refreshToken
                    )
                    .ifPresent(user -> {

                        user.setRefreshToken(null);

                        user.setRefreshTokenExpiry(null);

                        userRepository.save(user);
                    });
        }

        clearRefreshTokenCookie(response);
    }

    private String generateRefreshToken() {
        return UUID.randomUUID().toString();
    }

    private void setRefreshTokenCookie(
            HttpServletResponse response,
            String refreshToken
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                REFRESH_COOKIE_NAME,
                                refreshToken
                        )
                        .httpOnly(true)
                        .secure(false)
                        .sameSite("Lax")
                        .path("/api/auth")
                        .maxAge(
                                Duration.ofDays(
                                        REFRESH_TOKEN_EXPIRATION_DAYS
                                )
                        )
                        .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );
    }

    private void clearRefreshTokenCookie(
            HttpServletResponse response
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                REFRESH_COOKIE_NAME,
                                ""
                        )
                        .httpOnly(true)
                        .secure(false)
                        .sameSite("Lax")
                        .path("/api/auth")
                        .maxAge(Duration.ZERO)
                        .build();

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookie.toString()
        );
    }
}
