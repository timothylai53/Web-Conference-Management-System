package com.webcrafters.confease_backend.security;

import com.webcrafters.confease_backend.model.Role;
import com.webcrafters.confease_backend.model.UserRole;
import com.webcrafters.confease_backend.repository.RoleRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.repository.UserRoleRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Reads a user's role from the user_role table, for logins and for every request. */
@Component
public class RoleLookup implements CurrentRoles {

    /** What sign-up gives, and what a user without a role assignment counts as. */
    static final String DEFAULT_ROLE = "Author";

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;

    public RoleLookup(UserRepository userRepository, UserRoleRepository userRoleRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.roleRepository = roleRepository;
    }

    /** The user's first role assignment (users have one primary role), or Author when they have none. */
    public String roleOf(Long userId) {
        List<UserRole> assignments = userRoleRepository.findByUserId(userId);
        if (assignments.isEmpty()) {
            return DEFAULT_ROLE;
        }
        return roleRepository.findById(assignments.get(0).getRole_id())
                .map(Role::getRole_name)
                .orElse(DEFAULT_ROLE);
    }

    @Override
    public Optional<AuthUser> current(AuthUser fromToken) {
        if (!userRepository.existsById(fromToken.userId())) {
            return Optional.empty();
        }
        return Optional.of(new AuthUser(fromToken.userId(), roleOf(fromToken.userId())));
    }
}
