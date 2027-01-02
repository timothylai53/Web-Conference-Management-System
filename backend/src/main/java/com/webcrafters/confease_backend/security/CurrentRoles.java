package com.webcrafters.confease_backend.security;

import java.util.Optional;

/**
 * The role a user holds now. A token records the role at login, so without this a role the
 * Admin changed (or an account they deleted) kept working until the token expired.
 */
public interface CurrentRoles {

    /** The token's user with the role they hold now, or empty when the account no longer exists. */
    Optional<AuthUser> current(AuthUser fromToken);
}
