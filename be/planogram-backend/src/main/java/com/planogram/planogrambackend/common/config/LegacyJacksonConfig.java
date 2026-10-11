package com.planogram.planogrambackend.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the Jackson 2 mapper used for persisted embedding vectors.
 * Spring Boot 4 auto-configures Jackson 3, while JJWT and the existing
 * embedding persistence contract still use the Jackson 2 namespace.
 */
@Configuration
public class LegacyJacksonConfig {

    @Bean
    ObjectMapper legacyObjectMapper() {
        return new ObjectMapper();
    }
}
