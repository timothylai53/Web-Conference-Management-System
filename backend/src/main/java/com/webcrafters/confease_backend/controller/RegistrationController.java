package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Registration;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.RegistrationRepository;
import com.webcrafters.confease_backend.service.RegistrationPricing;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/registrations")
@CrossOrigin(origins = "http://localhost:4200")
public class RegistrationController {

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private Ownership ownership;

    @Autowired
    private ConferenceRepository conferenceRepository;

    @Autowired
    private RegistrationPricing pricing;

    // Fees the registration form shows; the payment amount is worked out from the same table
    @GetMapping("/prices")
    public Map<String, Object> getPrices() {
        return pricing.priceList();
    }

    private static void checkDietaryRequirements(String text) {
        if (text != null && text.trim().length() > Registration.MAX_DIETARY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Dietary requirements can be at most " + Registration.MAX_DIETARY_LENGTH + " characters");
        }
    }

    private boolean earlyBirdFor(Registration registration, Boolean requested) {
        return Boolean.TRUE.equals(requested) && pricing.earlyBirdAllowed(
                registration.getConference_id() == null ? null
                        : conferenceRepository.findById(registration.getConference_id()).orElse(null));
    }

    // Get all registrations
    @GetMapping
    public ResponseEntity<List<Registration>> getAllRegistrations() {
        List<Registration> registrations = registrationRepository.findAll();
        return ResponseEntity.ok(registrations);
    }

    // Get registration by ID
    @GetMapping("/{id}")
    public ResponseEntity<Registration> getRegistrationById(@PathVariable Long id, AuthUser currentUser) {
        Ownership.require(ownership.ownsRegistration(currentUser, id));
        Optional<Registration> registration = registrationRepository.findById(id);
        if (registration.isPresent()) {
            return ResponseEntity.ok(registration.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Get registrations by user ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Registration>> getRegistrationsByUserId(@PathVariable Long userId, AuthUser currentUser) {
        Ownership.require(currentUser.isSelfOr(userId, AuthUser.CHAIR));
        List<Registration> registrations = registrationRepository.findByUser_id(userId);
        return ResponseEntity.ok(registrations);
    }

    // Create a new registration
    @PostMapping
    public ResponseEntity<Registration> createRegistration(@RequestBody Registration registration, AuthUser currentUser) {
        registration.setUser_id(currentUser.userId());
        checkDietaryRequirements(registration.getDietary_requirements());
        // Paying is the only way to become paid, and early bird depends on the conference date
        registration.setPayment_status("pending");
        registration.setRegistered_at(new Timestamp(System.currentTimeMillis()));
        registration.setEarly_bird(earlyBirdFor(registration, registration.getEarly_bird()));
        Registration savedRegistration = registrationRepository.save(registration);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedRegistration);
    }

    // Update an existing registration
    @PutMapping("/{id}")
    public ResponseEntity<Registration> updateRegistration(@PathVariable Long id, @RequestBody Registration registrationDetails, AuthUser currentUser) {
        Ownership.require(ownership.ownsRegistration(currentUser, id));
        Optional<Registration> optionalRegistration = registrationRepository.findById(id);
        if (optionalRegistration.isPresent()) {
            Registration registration = optionalRegistration.get();
            // Update only non-null fields to allow partial updates
            if (registrationDetails.getConference_id() != null) {
                registration.setConference_id(registrationDetails.getConference_id());
            }
            if (registrationDetails.getRegistration_type() != null) {
                registration.setRegistration_type(registrationDetails.getRegistration_type());
            }
            if (registrationDetails.getEarly_bird() != null) {
                registration.setEarly_bird(earlyBirdFor(registration, registrationDetails.getEarly_bird()));
            }
            if (registrationDetails.getDietary_requirements() != null) {
                checkDietaryRequirements(registrationDetails.getDietary_requirements());
                registration.setDietary_requirements(registrationDetails.getDietary_requirements());
            }
            // Only the Chair or Admin can change the payment status by hand (for example to cancel)
            if (registrationDetails.getPayment_status() != null && currentUser.hasAnyRole(AuthUser.CHAIR)) {
                registration.setPayment_status(registrationDetails.getPayment_status());
            }
            // Note: registered_at is typically not updated, as it's a timestamp for when the registration was made

            Registration updatedRegistration = registrationRepository.save(registration);
            return ResponseEntity.ok(updatedRegistration);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a registration
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRegistration(@PathVariable Long id, AuthUser currentUser) {
        Ownership.require(ownership.ownsRegistration(currentUser, id));
        Optional<Registration> registration = registrationRepository.findById(id);
        if (registration.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        // A paid registration has a payment pointing at it; refunds go through the Chair
        if ("paid".equals(registration.get().getPayment_status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A paid registration can't be cancelled here. Please contact the conference chair about a refund.");
        }
        registrationRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}