package com.webcrafters.confease_backend.security;

import org.junit.jupiter.api.Test;

import static com.webcrafters.confease_backend.security.AccessRules.Decision.*;
import static org.assertj.core.api.Assertions.assertThat;

class AccessRulesTest {

    private static final AuthUser ADMIN = new AuthUser(1L, "Admin");
    private static final AuthUser CHAIR = new AuthUser(2L, "Chair");
    private static final AuthUser REVIEWER = new AuthUser(3L, "Reviewer");
    private static final AuthUser AUTHOR = new AuthUser(4L, "Author");

    private AccessRules.Decision check(String method, String path, AuthUser user) {
        return AccessRules.check(method, path, user);
    }

    @Test
    void loginRegisterAndReviewerSignUpAreOpenToEveryone() {
        assertThat(check("POST", "/api/auth/login", null)).isEqualTo(ALLOW);
        assertThat(check("POST", "/api/auth/register", null)).isEqualTo(ALLOW);
        assertThat(check("POST", "/api/reviewer-applications/submit", null)).isEqualTo(ALLOW);
    }

    @Test
    void publicConferenceInformationCanBeReadWithoutLoggingIn() {
        assertThat(check("GET", "/api/conferences", null)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/conferences/3", null)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/tracks", null)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/sessions", null)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/rooms", null)).isEqualTo(ALLOW);
    }

    @Test
    void corsPreflightIsNeverBlocked() {
        assertThat(check("OPTIONS", "/api/users", null)).isEqualTo(ALLOW);
    }

    @Test
    void everythingElseNeedsALogin() {
        assertThat(check("GET", "/api/papers/user/4", null)).isEqualTo(UNAUTHENTICATED);
        assertThat(check("POST", "/api/papers", null)).isEqualTo(UNAUTHENTICATED);
        assertThat(check("GET", "/api/users/4", null)).isEqualTo(UNAUTHENTICATED);
        assertThat(check("POST", "/api/payments", null)).isEqualTo(UNAUTHENTICATED);
    }

    @Test
    void userAndRoleManagementIsAdminOnly() {
        assertThat(check("GET", "/api/users", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("GET", "/api/users", CHAIR)).isEqualTo(FORBIDDEN);
        assertThat(check("GET", "/api/users", ADMIN)).isEqualTo(ALLOW);
        assertThat(check("DELETE", "/api/users/4", CHAIR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/user-roles", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/user-roles", ADMIN)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/reviewer-applications/pending", CHAIR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/reviewer-applications/approve/5", REVIEWER)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/reviewer-applications/approve/5", ADMIN)).isEqualTo(ALLOW);
    }

    @Test
    void conferenceSetupIsForChairsAndAdmins() {
        assertThat(check("POST", "/api/conferences", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/conferences", REVIEWER)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/conferences", CHAIR)).isEqualTo(ALLOW);
        assertThat(check("PUT", "/api/tracks/2", CHAIR)).isEqualTo(ALLOW);
        assertThat(check("DELETE", "/api/rooms/2", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/review-assignments", REVIEWER)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/review-assignments", CHAIR)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/papers", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("GET", "/api/papers", CHAIR)).isEqualTo(ALLOW);
        assertThat(check("PUT", "/api/papers/9", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("PUT", "/api/papers/9", CHAIR)).isEqualTo(ALLOW);
    }

    @Test
    void reviewingIsForReviewers() {
        assertThat(check("POST", "/api/reviews", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("POST", "/api/reviews", REVIEWER)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/reviewers", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("GET", "/api/reviewers", REVIEWER)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/reviewers", CHAIR)).isEqualTo(ALLOW);
    }

    @Test
    void ownDataEndpointsAreOpenToAnyLoggedInUserAndCheckedByTheController() {
        assertThat(check("POST", "/api/papers", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/papers/user/4", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("PUT", "/api/users/4", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("POST", "/api/registrations", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/payments", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("POST", "/api/files/upload", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("DELETE", "/api/files/upload/abc.pdf", AUTHOR)).isEqualTo(ALLOW);
        assertThat(check("GET", "/api/files/abc.pdf", AUTHOR)).isEqualTo(ALLOW);
    }

    @Test
    void uploadedFilesAreNotPublic() {
        assertThat(check("GET", "/api/files/abc.pdf", null)).isEqualTo(UNAUTHENTICATED);
    }

    @Test
    void anEndpointMissingFromTheTableIsAdminOnly() {
        assertThat(check("GET", "/api/something-new", AUTHOR)).isEqualTo(FORBIDDEN);
        assertThat(check("GET", "/api/something-new", null)).isEqualTo(UNAUTHENTICATED);
        assertThat(check("GET", "/api/something-new", ADMIN)).isEqualTo(ALLOW);
    }

    @Test
    void adminPassesEveryRoleCheck() {
        assertThat(check("POST", "/api/reviews", ADMIN)).isEqualTo(ALLOW);
        assertThat(check("POST", "/api/conferences", ADMIN)).isEqualTo(ALLOW);
    }
}
