package com.webcrafters.confease_backend.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T08:00:00Z");

    private TokenService at(Instant instant) {
        return new TokenService("test-secret", Duration.ofHours(8), Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void aTokenItIssuedIdentifiesTheUserAndRole() {
        String token = at(NOW).issue(7L, "Reviewer");

        assertThat(at(NOW).verify(token)).contains(new AuthUser(7L, "Reviewer"));
    }

    @Test
    void aTokenWithAnEditedPayloadIsRejected() {
        TokenService tokens = at(NOW);
        String token = tokens.issue(7L, "Author");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("7|Admin|9999999999".getBytes());
        String forged = forgedPayload + token.substring(token.indexOf('.'));

        assertThat(tokens.verify(forged)).isEmpty();
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRejected() {
        String token = new TokenService("other-secret", Duration.ofHours(8), Clock.fixed(NOW, ZoneOffset.UTC))
                .issue(7L, "Admin");

        assertThat(at(NOW).verify(token)).isEmpty();
    }

    @Test
    void anExpiredTokenIsRejected() {
        String token = at(NOW).issue(7L, "Author");

        assertThat(at(NOW.plus(Duration.ofHours(7))).verify(token)).isPresent();
        assertThat(at(NOW.plus(Duration.ofHours(9))).verify(token)).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(at(NOW).verify(null)).isEmpty();
        assertThat(at(NOW).verify("")).isEmpty();
        assertThat(at(NOW).verify("not-a-token")).isEmpty();
        assertThat(at(NOW).verify("a.b.c")).isEmpty();
    }
}
