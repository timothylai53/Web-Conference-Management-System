package com.webcrafters.confease_backend.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Hashes and checks passwords with BCrypt.
 *
 * Accounts created before hashing was added (and the seed users in sql/) still
 * hold plain text. {@link #matches} accepts those once so the caller can
 * replace them with a hash ({@link #needsUpgrade}).
 */
@Service
public class PasswordService {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    public boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null) {
            return false;
        }
        if (isHashed(stored)) {
            return encoder.matches(rawPassword, stored);
        }
        return stored.equals(rawPassword);
    }

    public boolean needsUpgrade(String stored) {
        return stored != null && !isHashed(stored);
    }

    /** Hashes a value unless it is already a BCrypt hash. */
    public String hashIfPlain(String stored) {
        return needsUpgrade(stored) ? hash(stored) : stored;
    }

    private boolean isHashed(String stored) {
        return stored.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
    }
}
