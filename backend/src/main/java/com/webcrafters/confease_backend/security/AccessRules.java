package com.webcrafters.confease_backend.security;

import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Set;

import static com.webcrafters.confease_backend.security.AuthUser.*;

/**
 * Who may call which API endpoint. The first matching rule wins; anything not listed is Admin only.
 *
 * Endpoints marked "any logged-in user" hand out only the caller's own data; the controller
 * checks ownership (own profile, papers, registrations, payments, assignments).
 */
public final class AccessRules {

    public enum Decision { ALLOW, UNAUTHENTICATED, FORBIDDEN }

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private static final Set<String> PUBLIC = Set.of("(public)");
    private static final Set<String> ANY_USER = Set.of("(any logged-in user)");
    private static final Set<String> ADMIN_ONLY = Set.of(ADMIN);

    /** methods: comma-separated or "*"; roles: PUBLIC, ANY_USER or the roles allowed (Admin always passes). */
    private record Rule(String methods, String pattern, Set<String> roles) {
        boolean matches(String method, String path) {
            return ("*".equals(methods) || Set.of(methods.split(",")).contains(method)) && MATCHER.match(pattern, path);
        }
    }

    private static final String WRITE = "POST,PUT,DELETE";

    private static final List<Rule> RULES = List.of(
            // Open to everyone
            new Rule("POST", "/api/auth/login", PUBLIC),
            new Rule("POST", "/api/auth/register", PUBLIC),
            new Rule("GET", "/api/auth/me", ANY_USER),
            new Rule("POST", "/api/reviewer-applications/submit", PUBLIC),
            new Rule("GET", "/api/conferences/**", PUBLIC),
            new Rule("GET", "/api/tracks/**", PUBLIC),
            new Rule("GET", "/api/sessions/**", PUBLIC),
            new Rule("GET", "/api/rooms/**", PUBLIC),
            new Rule("GET", "/api/schedules/**", PUBLIC),
            new Rule("GET", "/api/events/**", PUBLIC),
            new Rule("GET", "/api/keywords/**", PUBLIC),

            // Admin: users, roles, reviewer approval, logs
            new Rule("GET,POST", "/api/users", ADMIN_ONLY),
            new Rule("DELETE", "/api/users/*", ADMIN_ONLY),
            new Rule("*", "/api/user-roles/**", ADMIN_ONLY),
            new Rule(WRITE, "/api/roles/**", ADMIN_ONLY),
            new Rule("*", "/api/reviewer-applications/**", ADMIN_ONLY),
            new Rule("*", "/api/log-activities/**", ADMIN_ONLY),
            new Rule("*", "/api/email-logs/**", ADMIN_ONLY),
            new Rule("*", "/api/notifications/**", ADMIN_ONLY),
            new Rule(WRITE, "/api/reviewers/**", ADMIN_ONLY),
            new Rule("PUT,DELETE", "/api/payments/**", ADMIN_ONLY),

            // Chair: conference set-up and reviewer assignment
            new Rule(WRITE, "/api/conferences/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/tracks/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/sessions/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/rooms/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/schedules/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/events/**", Set.of(CHAIR)),
            new Rule(WRITE, "/api/score-criteria/**", Set.of(CHAIR)),
            new Rule("PUT,DELETE", "/api/keywords/**", Set.of(CHAIR)),
            new Rule("GET", "/api/review-assignments", Set.of(CHAIR)),
            new Rule(WRITE, "/api/review-assignments/**", Set.of(CHAIR)),
            new Rule("GET", "/api/papers", Set.of(CHAIR)),
            new Rule("PUT", "/api/papers/*", Set.of(CHAIR)),
            new Rule("GET", "/api/registrations", Set.of(CHAIR)),

            // Reviewer (and Chair): reviewing
            new Rule("GET", "/api/reviewers", Set.of(REVIEWER, CHAIR)),
            new Rule("*", "/api/reviews/**", Set.of(REVIEWER, CHAIR)),
            new Rule("*", "/api/review-scores/**", Set.of(REVIEWER, CHAIR)),
            new Rule("*", "/api/discussions/**", Set.of(REVIEWER, CHAIR)),

            // Any logged-in user; the controller limits these to the caller's own data
            new Rule("GET,PUT", "/api/users/*", ANY_USER),
            new Rule("*", "/api/papers/**", ANY_USER),
            new Rule("*", "/api/author/**", ANY_USER),
            new Rule("POST", "/api/keywords", ANY_USER),
            new Rule("*", "/api/paper-keywords/**", ANY_USER),
            new Rule("*", "/api/rebuttals/**", ANY_USER),
            new Rule("*", "/api/registrations/**", ANY_USER),
            new Rule("GET,POST", "/api/payments/**", ANY_USER),
            new Rule("GET", "/api/reviewers/**", ANY_USER),
            new Rule("GET", "/api/review-assignments/**", ANY_USER),
            new Rule("GET", "/api/roles/**", ANY_USER),
            new Rule("GET", "/api/score-criteria/**", ANY_USER),
            new Rule("POST", "/api/files/upload", ANY_USER),
            new Rule("DELETE", "/api/files/upload/*", ANY_USER),
            // FileController checks which paper or receipt the file belongs to
            new Rule("GET,DELETE", "/api/files/*", ANY_USER)
    );

    private AccessRules() {
    }

    public static Decision check(String method, String path, AuthUser user) {
        if ("OPTIONS".equals(method)) {
            return Decision.ALLOW;
        }
        Set<String> roles = RULES.stream()
                .filter(rule -> rule.matches(method, path))
                .map(Rule::roles)
                .findFirst()
                .orElse(ADMIN_ONLY);
        if (roles.equals(PUBLIC)) {
            return Decision.ALLOW;
        }
        if (user == null) {
            return Decision.UNAUTHENTICATED;
        }
        if (roles.equals(ANY_USER) || user.hasAnyRole(roles.toArray(String[]::new))) {
            return Decision.ALLOW;
        }
        return Decision.FORBIDDEN;
    }
}
