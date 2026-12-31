package com.webcrafters.confease_backend.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/**
 * Issues and checks login tokens: base64url("userId|role|expiresAtEpochSeconds") + "." + HMAC-SHA256 signature.
 *
 * The signing secret comes from APP_AUTH_SECRET. Without it a random secret is generated at
 * startup, which is safe but logs everyone out whenever the backend restarts.
 */
@Service
public class TokenService {

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final Duration ttl;
    private final Clock clock;

    @Autowired
    public TokenService(@Value("${app.auth.secret:}") String secret,
                        @Value("${app.auth.token-hours:8}") long tokenHours) {
        this(secret, Duration.ofHours(tokenHours), Clock.systemUTC());
    }

    TokenService(String secret, Duration ttl, Clock clock) {
        if (secret == null || secret.isBlank()) {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            this.secret = random;
            log.warn("APP_AUTH_SECRET is not set; using a random signing secret (logins end when the backend restarts)");
        } else {
            this.secret = secret.getBytes(StandardCharsets.UTF_8);
        }
        this.ttl = ttl;
        this.clock = clock;
    }

    public String issue(Long userId, String role) {
        long expiresAt = clock.instant().plus(ttl).getEpochSecond();
        String payload = ENCODER.encodeToString((userId + "|" + role + "|" + expiresAt).getBytes(StandardCharsets.UTF_8));
        return payload + "." + sign(payload);
    }

    public Optional<AuthUser> verify(String token) {
        if (token == null) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 2) {
            return Optional.empty();
        }
        byte[] expected = sign(parts[0]).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, parts[1].getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        try {
            String[] fields = new String(DECODER.decode(parts[0]), StandardCharsets.UTF_8).split("\\|");
            if (fields.length != 3 || Long.parseLong(fields[2]) < clock.instant().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(new AuthUser(Long.parseLong(fields[0]), fields[1]));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENCODER.encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }
}
