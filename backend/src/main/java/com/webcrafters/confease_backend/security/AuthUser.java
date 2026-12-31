package com.webcrafters.confease_backend.security;

/** The logged-in user taken from a verified token. Admin passes every role check. */
public record AuthUser(Long userId, String role) {

    public static final String ADMIN = "Admin";
    public static final String CHAIR = "Chair";
    public static final String REVIEWER = "Reviewer";

    public boolean isAdmin() {
        return ADMIN.equals(role);
    }

    public boolean hasAnyRole(String... roles) {
        if (isAdmin()) {
            return true;
        }
        for (String r : roles) {
            if (r.equals(role)) {
                return true;
            }
        }
        return false;
    }

    /** True for the user with this id, or for anyone holding one of the roles. */
    public boolean isSelfOr(Long id, String... roles) {
        return userId.equals(id) || hasAnyRole(roles);
    }
}
