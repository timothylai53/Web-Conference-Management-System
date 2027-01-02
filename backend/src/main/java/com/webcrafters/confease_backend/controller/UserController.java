package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.service.PasswordService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "http://localhost:4200")
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordService passwordService;

    // GET /users — list all users
    @GetMapping
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // GET /users/{id} — view user by ID
    @GetMapping("/{id}")
    public ResponseEntity<User> getUserById(@PathVariable Long id, AuthUser currentUser) {
        Ownership.require(currentUser.isSelfOr(id));
        return userRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // POST /users — add a new user
    @PostMapping
    public User createUser(@RequestBody User user) {
        if (user.getPassword_hash() != null) {
            user.setPassword_hash(passwordService.hash(user.getPassword_hash()));
        }
        return userRepository.save(user);
    }

    // PUT /users/{id} — update user
    // Fields left out of the body (null) keep their current value, so the profile
    // page can save without resending the password. Timestamps are never taken from the client.
    @PutMapping("/{id}")
    public ResponseEntity<User> updateUser(
            @PathVariable Long id, @RequestBody User updatedUser, AuthUser currentUser) {
        Ownership.require(currentUser.isSelfOr(id));

        return userRepository.findById(id)
                .map(existingUser -> {
                    if (updatedUser.getEmail() != null) {
                        // Emails are unique; say so instead of the database's refusal
                        boolean taken = userRepository.findByEmail(updatedUser.getEmail())
                                .filter(other -> !other.getUser_id().equals(existingUser.getUser_id()))
                                .isPresent();
                        if (taken) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already used by another account");
                        }
                        existingUser.setEmail(updatedUser.getEmail());
                    }
                    String newPassword = updatedUser.getPassword_hash();
                    if (newPassword != null && !newPassword.isBlank()) {
                        existingUser.setPassword_hash(passwordService.hash(newPassword));
                    }
                    if (updatedUser.getFirst_name() != null) existingUser.setFirst_name(updatedUser.getFirst_name());
                    if (updatedUser.getLast_name() != null) existingUser.setLast_name(updatedUser.getLast_name());
                    if (updatedUser.getAffiliation() != null) existingUser.setAffiliation(updatedUser.getAffiliation());
                    if (updatedUser.getCountry() != null) existingUser.setCountry(updatedUser.getCountry());
                    if (updatedUser.getCategory() != null) existingUser.setCategory(updatedUser.getCategory());
                    if (updatedUser.getOrcid() != null) existingUser.setOrcid(updatedUser.getOrcid());
                    if (updatedUser.getProfile_picture() != null) existingUser.setProfile_picture(updatedUser.getProfile_picture());
                    // Nothing verifies emails yet, so only an Admin can mark one verified
                    if (updatedUser.getIs_email_verified() != null && currentUser.isAdmin()) {
                        existingUser.setIs_email_verified(updatedUser.getIs_email_verified());
                    }

                    return ResponseEntity.ok(userRepository.save(existingUser));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // DELETE /users/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Long id) {
        return userRepository.findById(id)
                .map(user -> {
                    userRepository.delete(user);
                    return ResponseEntity.ok("User deleted successfully.");
                })
                .orElse(ResponseEntity.notFound().build());
    }
}