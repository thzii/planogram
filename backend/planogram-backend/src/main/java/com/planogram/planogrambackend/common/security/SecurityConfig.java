package com.planogram.planogrambackend.common.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Value("${AI_CALLBACK_SECRET:}")
    private String aiCallbackSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http

                /*
                 * ==============================
                 * CORS
                 * ==============================
                 */
                .cors(cors -> {})

                /*
                 * ==============================
                 * CSRF
                 * ==============================
                 */
                .csrf(AbstractHttpConfigurer::disable)

                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                SecurityErrorWriter.write(request, response,
                                        HttpStatus.UNAUTHORIZED.value(), "UNAUTHENTICATED",
                                        "Authentication is required"))
                        .accessDeniedHandler((request, response, exception) ->
                                SecurityErrorWriter.write(request, response,
                                        HttpStatus.FORBIDDEN.value(), "ACCESS_DENIED",
                                        "You do not have permission to access this resource")))

                /*
                 * ==============================
                 * AUTHORIZATION
                 * ==============================
                 */
                .authorizeHttpRequests(auth -> auth

                        /*
                         * ==============================
                         * PUBLIC AUTHENTICATION
                         * ==============================
                         */
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/error"
                        ).permitAll()

                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/auth/profile").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/auth/change-password").authenticated()

                        .requestMatchers(HttpMethod.POST, "/api/organization-registrations").permitAll()
                        .requestMatchers("/api/system/**").hasRole("SYSTEM_ADMIN")

                        .requestMatchers(HttpMethod.POST, AiCallbackAuthFilter.PATH)
                        .hasAuthority(AiWorkerAuthenticationToken.AUTHORITY)
                        .requestMatchers("/api/ai/**")
                        .hasAuthority(AiWorkerAuthenticationToken.AUTHORITY)

                        .requestMatchers(HttpMethod.GET, "/api/inspections", "/api/inspections/*")
                        .hasAnyRole("ADMIN", "FIELD_AGENT", "SALES_MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/inspections/analyze")
                        .hasAnyRole("ADMIN", "FIELD_AGENT", "SALES_MANAGER")

                        .requestMatchers(HttpMethod.GET, "/api/dashboard/**")
                        .hasAnyRole("ADMIN", "FIELD_AGENT", "SALES_MANAGER")

                        .requestMatchers(HttpMethod.POST, "/api/media/upload")
                        .hasAnyRole("ADMIN", "FIELD_AGENT", "SALES_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/media/files/**").authenticated()

                        .requestMatchers(HttpMethod.POST, "/api/planograms")
                        .hasAnyRole("ADMIN", "SALES_MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/planograms/*/duplicate")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/planograms/*/status")
                        .hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/planograms/*")
                        .hasAnyRole("ADMIN", "SALES_MANAGER")
                        .requestMatchers(HttpMethod.GET, "/api/planograms", "/api/planograms/*")
                        .hasAnyRole("ADMIN", "FIELD_AGENT", "SALES_MANAGER")

                        /*
                         * ==============================
                         * CORS PREFLIGHT
                         * ==============================
                         */
                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/**"
                        ).permitAll()

                        /*
                         * ==============================
                         * USER MANAGEMENT
                         * ==============================
                         *
                         * Chỉ ADMIN của Organization.
                         */
                        .requestMatchers(
                                "/api/users/**"
                        ).hasRole("ADMIN")

                        /*
                         * ==============================
                         * STORE MANAGEMENT
                         * ==============================
                         *
                         * Store ownership is enforced by Store.OrgID in the
                         * service layer. Route-role changes belong to P0-003.
                         *
                         * Chỉ SYSTEM_ADMIN:
                         * - Create
                         * - Update
                         * - Delete
                         * - Xem toàn bộ Store
                         */

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/stores/all"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/stores"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/stores/*"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/stores/*"
                        ).hasRole("SYSTEM_ADMIN")

                        /*
                         * ==============================
                         * ORGANIZATION STORE VIEW
                         * ==============================
                         *
                         * Organization users only see stores whose OrgID
                         * matches the authenticated organization.
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/stores",
                                "/api/stores/*"
                        ).hasAnyRole(
                                "ADMIN",
                                "FIELD_AGENT",
                                "SALES_MANAGER"
                        )

                        /*
                         * ==============================
                         * COMPETITOR PRODUCT - GLOBAL MASTER
                         * ==============================
                         *
                         * SYSTEM_ADMIN:
                         * - Xem toàn bộ competitor
                         * - Create
                         * - Update
                         * - Deactivate
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/competitor-products",
                                "/api/competitor-products/*"
                        ).hasAnyRole(
                                "SYSTEM_ADMIN",
                                "ADMIN"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/competitor-products"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/competitor-products/*"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/competitor-products/*"
                        ).hasRole("SYSTEM_ADMIN")

                        /*
                         * ==============================
                         * COMPETITOR PRODUCT - ORGANIZATION
                         * ==============================
                         *
                         * ADMIN:
                         * - Assign competitor vào Organization
                         * - Remove competitor khỏi Organization
                         *
                         * ADMIN KHÔNG tạo global competitor.
                         */
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/competitor-products/*/assign"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/competitor-products/*/assign"
                        ).hasRole("ADMIN")

                        /*
                         * ==============================
                         * MASTER DATA
                         * ==============================
                         *
                         * GET:
                         * ADMIN / FIELD_AGENT / SALES_MANAGER
                         *
                         * Global Brand/Category writes are SYSTEM_ADMIN only.
                         * Organization-scoped Product writes are ADMIN only.
                         */

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/brands/**",
                                "/api/categories/**"
                        ).hasAnyRole(
                                "SYSTEM_ADMIN",
                                "ADMIN",
                                "FIELD_AGENT",
                                "SALES_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "FIELD_AGENT",
                                "SALES_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/brands",
                                "/api/categories"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/brands/*",
                                "/api/categories/*"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/brands/*",
                                "/api/categories/*"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/categories/*/subcategories",
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        /*
                         * ==============================
                         * ALL OTHER ENDPOINTS
                         * ==============================
                         */
                        .anyRequest().denyAll()
                )

                /*
                 * ==============================
                 * STATELESS
                 * ==============================
                 */
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                /*
                 * ==============================
                 * JWT FILTER
                 * ==============================
                 */
                .addFilterBefore(
                        jwtAuthFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .addFilterAfter(new AiCallbackAuthFilter(aiCallbackSecret), JwtAuthFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config
    ) throws Exception {

        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }
}
