package com.webcrafters.confease_backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    private CorsConfiguration apiCors() {
        var registry = new CorsRegistry() {
            Map<String, CorsConfiguration> all() {
                return getCorsConfigurations();
            }
        };
        new CorsConfig().corsConfigurer().addCorsMappings(registry);
        return registry.all().get("/**");
    }

    @Test
    void allowsTheFrontendOnThisMachineAndInJenkins() {
        CorsConfiguration cors = apiCors();
        // The Docker frontend calls the API on whichever host its page was opened from
        for (String origin : List.of("http://localhost:4200", "http://127.0.0.1:4200", "http://host.docker.internal:4200")) {
            assertThat(cors.checkOrigin(origin)).as(origin).isEqualTo(origin);
        }
    }

    @Test
    void refusesOtherSites() {
        assertThat(apiCors().checkOrigin("http://evil.example")).isNull();
        assertThat(apiCors().checkOrigin("http://localhost:3000")).isNull();
    }
}
