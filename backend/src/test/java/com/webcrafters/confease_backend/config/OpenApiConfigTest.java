package com.webcrafters.confease_backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    private final OpenAPI api = new OpenApiConfig().confEaseOpenApi();

    @Test
    void describesTheApi() {
        assertThat(api.getInfo().getTitle()).isEqualTo("ConfEase API");
    }

    // Swagger UI's Authorize button sends the login token the same way the frontend does
    @Test
    void declaresTheBearerLoginToken() {
        SecurityScheme scheme = api.getComponents().getSecuritySchemes().get("bearerAuth");
        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(api.getSecurity()).anySatisfy(req -> assertThat(req).containsKey("bearerAuth"));
    }
}
