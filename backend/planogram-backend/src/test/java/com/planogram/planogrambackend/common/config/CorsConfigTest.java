package com.planogram.planogrambackend.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    void allowsBothLocalFrontendOrigins() {
        CorsConfig corsConfig = new CorsConfig(
                "http://localhost:5173,http://127.0.0.1:5173"
        );

        CorsConfigurationSource source = corsConfig.corsConfigurationSource();
        CorsConfiguration configuration = source.getCorsConfiguration(new MockHttpServletRequest());

        assertThat(configuration).isNotNull();
        assertThat(configuration.getAllowedOrigins()).containsExactly(
                "http://localhost:5173",
                "http://127.0.0.1:5173"
        );
        assertThat(configuration.getAllowCredentials()).isTrue();
    }

    @Test
    void trimsAndDeduplicatesConfiguredOrigins() {
        CorsConfig corsConfig = new CorsConfig(
                " http://localhost:5173, http://127.0.0.1:5173, http://localhost:5173 "
        );

        CorsConfiguration configuration = corsConfig.corsConfigurationSource()
                .getCorsConfiguration(new MockHttpServletRequest());

        assertThat(configuration).isNotNull();
        assertThat(configuration.getAllowedOrigins()).containsExactly(
                "http://localhost:5173",
                "http://127.0.0.1:5173"
        );
    }
}
