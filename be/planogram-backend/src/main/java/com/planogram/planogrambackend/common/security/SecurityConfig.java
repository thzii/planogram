package com.planogram.planogrambackend.common.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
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
                                "/error"
                        ).permitAll()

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
                         * STORE MASTER
                         * ==============================
                         *
                         * Store là global master data.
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
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/stores/*"
                        ).hasRole("SYSTEM_ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/stores/*"
                        ).hasRole("SYSTEM_ADMIN")

                        /*
                         * ==============================
                         * ORGANIZATION STORE
                         * ==============================
                         *
                         * Chỉ SYSTEM_ADMIN được:
                         * - Assign Store
                         * - Xem mapping
                         * - Remove mapping
                         */

                        .requestMatchers(
                                "/api/organization-stores/**"
                        ).hasRole("SYSTEM_ADMIN")

                        /*
                         * ==============================
                         * ORGANIZATION STORE VIEW
                         * ==============================
                         *
                         * Organization users chỉ được
                         * xem Store đã được assign.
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
                         * POST / PUT / DELETE:
                         * ADMIN
                         */

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/brands/**",
                                "/api/categories/**",
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasAnyRole(
                                "ADMIN",
                                "FIELD_AGENT",
                                "SALES_MANAGER"
                        )

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/brands/**",
                                "/api/categories/**",
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/brands/**",
                                "/api/categories/**",
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/brands/**",
                                "/api/categories/**",
                                "/api/subcategories/**",
                                "/api/products/**"
                        ).hasRole("ADMIN")

                        /*
                         * ==============================
                         * ALL OTHER ENDPOINTS
                         * ==============================
                         */
                        .anyRequest().authenticated()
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
                );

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