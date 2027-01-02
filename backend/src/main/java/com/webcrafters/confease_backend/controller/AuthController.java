package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.RoleLookup;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.model.UserRole;
import com.webcrafters.confease_backend.model.Role;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.repository.UserRoleRepository;
import com.webcrafters.confease_backend.repository.RoleRepository;
import com.webcrafters.confease_backend.service.PasswordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private UserRoleRepository userRoleRepository;
    
    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordService passwordService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private RoleLookup roleLookup;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> loginRequest) {
        String email = loginRequest.get("email");
        String password = loginRequest.get("password");

        // Find user by email
        Optional<User> userOpt = userRepository.findByEmail(email);

        if (userOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password"));
        }

        User user = userOpt.get();

        if (!passwordService.matches(password, user.getPassword_hash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password"));
        }

        // Replace a legacy plain-text password with its hash now that we know it
        if (passwordService.needsUpgrade(user.getPassword_hash())) {
            user.setPassword_hash(passwordService.hash(password));
            userRepository.save(user);
        }

        return ResponseEntity.ok(signedIn(user, roleLookup.roleOf(user.getUser_id())));
    }

    /**
     * The logged-in user as they are now, with a fresh token. The page asks on start-up, so a role
     * the Admin changed shows without logging in again.
     */
    @GetMapping("/me")
    public ResponseEntity<?> me(AuthUser currentUser) {
        // The role was read from user_role for this request (see AuthInterceptor)
        return userRepository.findById(currentUser.userId())
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(signedIn(user, currentUser.role())))
                .orElse(ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please log in")));
    }

    /** What login answers: the user without their password, and a token carrying their role. */
    private Map<String, Object> signedIn(User user, String roleName) {
        Map<String, Object> response = new HashMap<>();
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("user_id", user.getUser_id());
        userMap.put("email", user.getEmail());
        userMap.put("first_name", user.getFirst_name());
        userMap.put("last_name", user.getLast_name());
        userMap.put("affiliation", user.getAffiliation());
        userMap.put("country", user.getCountry());
        userMap.put("role", roleName);
        userMap.put("category", user.getCategory());
        userMap.put("orcid", user.getOrcid());

        response.put("user", userMap);
        response.put("token", tokenService.issue(user.getUser_id(), roleName));
        return response;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody User user) {
        // Check if email already exists
        Optional<User> existingUser = userRepository.findByEmail(user.getEmail());
        if (existingUser.isPresent()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Email already registered"));
        }

        String rawPassword = user.getPassword_hash();
        if (rawPassword == null || rawPassword.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Password is required"));
        }
        user.setPassword_hash(passwordService.hash(rawPassword));

        // A new account's email is unverified, whatever the request says
        user.setIs_email_verified(false);

        // Save user
        User savedUser = userRepository.save(user);
        
        // Assign default "Author" role to new user
        String roleName = "Author";
        try {
            Optional<Role> authorRoleOpt = roleRepository.findAll().stream()
                .filter(r -> r.getRole_name().equals("Author"))
                .findFirst();
            
            if (authorRoleOpt.isPresent()) {
                UserRole userRole = new UserRole();
                userRole.setUser_id(savedUser.getUser_id());
                userRole.setRole_id(authorRoleOpt.get().getRole_id());
                userRole.setAssigned_at(new java.sql.Timestamp(System.currentTimeMillis()));
                userRoleRepository.save(userRole);
            }
        } catch (Exception e) {
            // If role assignment fails, continue with default
        }

        // Return user info (without password)
        Map<String, Object> response = new HashMap<>();
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("user_id", savedUser.getUser_id());
        userMap.put("email", savedUser.getEmail());
        userMap.put("first_name", savedUser.getFirst_name());
        userMap.put("last_name", savedUser.getLast_name());
        userMap.put("role", roleName);
        
        response.put("user", userMap);
        return ResponseEntity.ok(response);
    }
}
