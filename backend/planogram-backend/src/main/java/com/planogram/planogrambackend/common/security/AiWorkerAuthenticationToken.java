package com.planogram.planogrambackend.common.security;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/** Request-local worker identity; never issued as an application role or JWT. */
public final class AiWorkerAuthenticationToken extends AbstractAuthenticationToken {
    public static final String AUTHORITY = "AI_CALLBACK";
    private final Object principal;

    public AiWorkerAuthenticationToken(Object principal) {
        super(List.of(new SimpleGrantedAuthority(AUTHORITY)));
        this.principal = principal;
        setAuthenticated(true);
    }

    @Override public Object getCredentials() { return null; }
    @Override public Object getPrincipal() { return principal; }
}
