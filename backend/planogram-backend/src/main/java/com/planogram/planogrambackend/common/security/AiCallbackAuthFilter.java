package com.planogram.planogrambackend.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Adds worker trust to the already verified JWT organization, only on callbacks. */
public final class AiCallbackAuthFilter extends OncePerRequestFilter {
    public static final String PATH = "/api/inspections/ai-callback";
    public static final String AI_PATH_PREFIX = "/api/ai/";
    public static final String HEADER = "X-AI-Worker-Secret";
    private final byte[] secret;

    public AiCallbackAuthFilter(String secret) {
        // Missing/short configuration disables callbacks, without changing ordinary APIs.
        this.secret = secret != null && secret.length() >= 32 && !secret.isBlank()
                ? secret.getBytes(StandardCharsets.UTF_8) : new byte[0];
    }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean inspectionCallback = "POST".equals(request.getMethod()) && PATH.equals(path);
        boolean workerApi = path.startsWith(AI_PATH_PREFIX);
        return !inspectionCallback && !workerApi;
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                              FilterChain chain) throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            SecurityErrorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHENTICATED", "Worker authentication is required");
            return;
        }
        String supplied = request.getHeader(HEADER);
        if (supplied == null || supplied.isBlank()) {
            SecurityErrorWriter.write(request, response, HttpServletResponse.SC_FORBIDDEN,
                    "ACCESS_DENIED", "Worker secret is required");
            return;
        }
        if (secret.length == 0 || !MessageDigest.isEqual(secret, supplied.getBytes(StandardCharsets.UTF_8))) {
            SecurityErrorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHENTICATED", "Worker authentication is invalid");
            return;
        }
        var worker = new AiWorkerAuthenticationToken(authentication.getPrincipal());
        worker.setDetails(authentication.getDetails());
        SecurityContextHolder.getContext().setAuthentication(worker);
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
    }
}
