package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.ForgotPasswordRequest;
import com.planogram.planogrambackend.auth.dto.request.ResetPasswordRequest;
import com.planogram.planogrambackend.auth.entity.PasswordResetToken;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.repository.PasswordResetTokenRepository;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;

    @Value("${password-reset.frontend-url}")
    private String frontendUrl;

    @Value("${password-reset.expiry-minutes:15}")
    private long expiryMinutes;

    @Value("${password-reset.mail-from:}")
    private String mailFrom;

    @Transactional
    public void requestReset(ForgotPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(email)
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .ifPresent(this::issueAndSend);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken token = tokenRepository.findByTokenHash(hash(request.getToken()))
                .orElseThrow(this::invalidToken);
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)
                || !Boolean.TRUE.equals(token.getUser().getIsActive())) {
            throw invalidToken();
        }
        User user = token.getUser();
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "New password must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        token.setUsedAt(now);
        tokenRepository.findAllByUserUserIdAndUsedAtIsNull(user.getUserId()).forEach(item -> item.setUsedAt(now));
        sessionRepository.findAllByUserUserIdOrderByCreatedAtDesc(user.getUserId()).forEach(session -> {
            if (session.getRevokedAt() == null) session.setRevokedAt(now);
        });
    }

    private void issueAndSend(User user) {
        LocalDateTime now = LocalDateTime.now();
        if (tokenRepository.findTopByUserUserIdOrderByRequestedAtDesc(user.getUserId())
                .filter(token -> token.getRequestedAt() != null
                        && token.getRequestedAt().isAfter(now.minusMinutes(1)))
                .isPresent()) {
            return;
        }
        tokenRepository.findAllByUserUserIdAndUsedAtIsNull(user.getUserId())
                .forEach(token -> token.setUsedAt(now));
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        PasswordResetToken token = new PasswordResetToken();
        token.setResetTokenId(UUID.randomUUID().toString());
        token.setUser(user);
        token.setTokenHash(hash(rawToken));
        token.setExpiresAt(now.plusMinutes(expiryMinutes));
        tokenRepository.save(token);
        try {
            sendEmail(user, rawToken);
        } catch (Exception exception) {
            log.error("Password reset email delivery failed for user {}", user.getUserId(), exception);
        }
    }

    private void sendEmail(User user, String rawToken) throws Exception {
        String base = frontendUrl.replaceAll("/+$", "");
        String link = base + "/reset-password?token=" + rawToken;
        String name = HtmlUtils.htmlEscape(user.getFullName());
        var message = mailSender.createMimeMessage();
        var helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
        helper.setFrom(mailFrom);
        helper.setTo(user.getEmail());
        helper.setSubject("Reset your PLANORA password");
        helper.setText("""
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f1115">
                  <h2>Password reset requested</h2>
                  <p>Hello %s,</p>
                  <p>Use the button below to set a new password. This link expires in %d minutes and can be used once.</p>
                  <p style="margin:28px 0"><a href="%s" style="background:#e8702a;color:white;text-decoration:none;padding:12px 20px;border-radius:999px">Reset password</a></p>
                  <p style="font-size:12px;color:#64748b">If you did not request this, you can safely ignore this email. Never share this link.</p>
                </div>
                """.formatted(name, expiryMinutes, link), true);
        mailSender.send(message);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "The password reset link is invalid or expired");
    }
}
