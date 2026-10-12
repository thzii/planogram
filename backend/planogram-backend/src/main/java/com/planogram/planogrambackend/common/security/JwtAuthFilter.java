package com.planogram.planogrambackend.common.security;

import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);

        try {
            try {
                String username = jwtUtil.extractUsername(jwt);
                String orgId = jwtUtil.extractOrgId(jwt);
                String tokenRole = jwtUtil.extractRole(jwt);

                if (username == null) {
                    SecurityErrorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                            "UNAUTHENTICATED", "The access token is invalid or expired");
                    return;
                }

                User user = userRepository.findByUsernameBypassTenant(username)
                        .filter(candidate -> Boolean.TRUE.equals(candidate.getIsActive()))
                        .orElseThrow();
                UserDetails userDetails =
                        userDetailsService.loadUserByUsername(username);

                if (!jwtUtil.isTokenValid(jwt, userDetails)
                        || user.getRole() == null
                        || !user.getRole().name().equals(tokenRole)
                        || !matchesOrganizationClaim(user, orgId)) {
                    SecurityErrorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                            "UNAUTHENTICATED", "The access token is invalid or expired");
                    return;
                }

                /*
                 * JWT đã được verify thành công.
                 * Lúc này mới set tenant context.
                 */
                if (user.getRole() != UserRole.SYSTEM_ADMIN) {
                    TenantContext.setTenantId(orgId);
                }

                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );

                authToken.setDetails(
                        new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                );

                SecurityContextHolder
                        .getContext()
                        .setAuthentication(authToken);

            } catch (Exception e) {

                SecurityContextHolder.clearContext();

                SecurityErrorWriter.write(request, response, HttpServletResponse.SC_UNAUTHORIZED,
                        "UNAUTHENTICATED", "The access token is invalid or expired");
                return;
            }

            // Downstream application failures are not authentication failures.
            filterChain.doFilter(request, response);
        } finally {

            TenantContext.clear();
        }
    }

    private boolean matchesOrganizationClaim(User user, String tokenOrgId) {
        if (user.getRole() == UserRole.SYSTEM_ADMIN) {
            return user.getOrgId() == null && (tokenOrgId == null || tokenOrgId.isBlank());
        }
        return user.getOrgId() != null
                && !user.getOrgId().isBlank()
                && Objects.equals(user.getOrgId(), tokenOrgId);
    }
}
