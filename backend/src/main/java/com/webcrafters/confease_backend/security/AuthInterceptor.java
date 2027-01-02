package com.webcrafters.confease_backend.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * Reads the "Authorization: Bearer <token>" header on every /api request, stores the
 * logged-in user (with the role they hold now) as a request attribute, and applies {@link AccessRules}.
 */
public class AuthInterceptor implements HandlerInterceptor {

    static final String USER_ATTRIBUTE = AuthUser.class.getName();

    private final TokenService tokenService;
    private final CurrentRoles currentRoles;

    public AuthInterceptor(TokenService tokenService, CurrentRoles currentRoles) {
        this.tokenService = tokenService;
        this.currentRoles = currentRoles;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());

        AuthUser user = null;
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            user = tokenService.verify(header.substring(7)).flatMap(currentRoles::current).orElse(null);
        }
        request.setAttribute(USER_ATTRIBUTE, user);

        switch (AccessRules.check(request.getMethod(), path, user)) {
            case ALLOW:
                return true;
            case UNAUTHENTICATED:
                reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in");
                return false;
            default:
                reject(response, HttpServletResponse.SC_FORBIDDEN, "You do not have access to this");
                return false;
        }
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
