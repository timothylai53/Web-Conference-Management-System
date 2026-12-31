package com.webcrafters.confease_backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API docs served by springdoc at /swagger-ui.html (JSON at /v3/api-docs).
 * Log in with POST /api/auth/login, then paste the returned token into Authorize.
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI confEaseOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ConfEase API")
                        .version("1.0")
                        .description("Conference management: papers, reviews, registrations and payments. "
                                + "Most endpoints need the token from POST /api/auth/login; "
                                + "see the README for which role may call what."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .description("Token from POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
