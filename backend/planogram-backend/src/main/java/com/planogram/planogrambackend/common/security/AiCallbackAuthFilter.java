package com.planogram.planogrambackend.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Authenticates the shared AI worker and binds each request to its explicit organization. */
public final class AiCallbackAuthFilter extends OncePerRequestFilter {
    public static final String PATH = "/api/inspections/ai-callback";
    public static final String AI_PATH_PREFIX = "/api/ai/";
    public static final String HEADER = "X-AI-Worker-Secret";
    public static final String ORGANIZATION_HEADER = "X-Organization-Id";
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
        boolean workerMedia = "GET".equals(request.getMethod())
                && path.startsWith("/api/media/files/") && request.getHeader(HEADER) != null;
        return !inspectionCallback && !workerApi && !workerMedia;
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                              FilterChain chain) throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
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
        String organizationId = request.getHeader(ORGANIZATION_HEADER);
        if (organizationId == null || TenantContext.DEFAULT_TENANT.equals(organizationId)
                || !organizationId.matches("[A-Za-z0-9_-]{1,64}")) {
            SecurityErrorWriter.write(request, response, HttpServletResponse.SC_BAD_REQUEST,
                    "INVALID_REQUEST", "Worker organization is required");
            return;
        }
        String previousTenant = TenantContext.getTenantId();
        var worker = new AiWorkerAuthenticationToken("ai-worker");
        worker.setDetails(organizationId);
        TenantContext.setTenantId(organizationId);
        SecurityContextHolder.getContext().setAuthentication(worker);
        try {
            chain.doFilter(request, response);
        } finally {
            if (authentication == null) SecurityContextHolder.clearContext();
            else SecurityContextHolder.getContext().setAuthentication(authentication);
            if (TenantContext.DEFAULT_TENANT.equals(previousTenant)) TenantContext.clear();
            else TenantContext.setTenantId(previousTenant);
        }
    }
}
