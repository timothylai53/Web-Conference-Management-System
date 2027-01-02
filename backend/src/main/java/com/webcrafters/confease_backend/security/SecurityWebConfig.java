package com.webcrafters.confease_backend.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class SecurityWebConfig implements WebMvcConfigurer {

    private final TokenService tokenService;
    private final CurrentRoles currentRoles;

    public SecurityWebConfig(TokenService tokenService, CurrentRoles currentRoles) {
        this.tokenService = tokenService;
        this.currentRoles = currentRoles;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor(tokenService, currentRoles)).addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserResolver());
    }
}
