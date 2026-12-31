package com.webcrafters.confease_backend.controller;

import java.util.stream.Collectors;
import java.util.Set;
import com.webcrafters.confease_backend.repository.RegistrationRepository;
import com.webcrafters.confease_backend.model.Registration;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Payment;
import com.webcrafters.confease_backend.repository.PaymentRepository;
import com.webcrafters.confease_backend.service.RegistrationPricing;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "http://localhost:4200")
public class PaymentController {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private Ownership ownership;

    @Autowired
    private RegistrationPricing pricing;

    // Get all payments
    @GetMapping
    // Admin and Chair see every payment; everyone else only payments for their own registrations
    public ResponseEntity<List<Payment>> getAllPayments(AuthUser currentUser) {
        List<Payment> payments = paymentRepository.findAll();
        if (!currentUser.hasAnyRole(AuthUser.CHAIR)) {
            Set<Long> ownRegistrations = registrationRepository.findByUser_id(currentUser.userId()).stream()
                    .map(Registration::getRegistration_id)
                    .collect(Collectors.toSet());
            payments = payments.stream()
                    .filter(p -> ownRegistrations.contains(p.getRegistration_id()))
                    .collect(Collectors.toList());
        }
        return ResponseEntity.ok(payments);
    }

    // Get payment by ID
    @GetMapping("/{id}")
    public ResponseEntity<Payment> getPaymentById(@PathVariable Long id, AuthUser currentUser) {
        Optional<Payment> payment = paymentRepository.findById(id);
        if (payment.isPresent()) {
            Ownership.require(ownership.ownsRegistration(currentUser, payment.get().getRegistration_id()));
            return ResponseEntity.ok(payment.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Create a new payment
    @PostMapping
    public ResponseEntity<Payment> createPayment(@RequestBody Payment payment, AuthUser currentUser) {
        Ownership.require(ownership.ownsRegistration(currentUser, payment.getRegistration_id()));
        Registration registration = registrationRepository.findById(payment.getRegistration_id()).orElse(null);
        if (registration == null) {
            return ResponseEntity.notFound().build();
        }
        if ("paid".equals(registration.getPayment_status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This registration is already paid");
        }

        // The amount is never taken from the request
        payment.setAmount(pricing.amountFor(registration));
        payment.setCurrency(RegistrationPricing.CURRENCY);
        payment.setStatus("paid");
        if (payment.getPaid_at() == null) {
            payment.setPaid_at(new java.sql.Timestamp(System.currentTimeMillis()));
        }
        Payment savedPayment = paymentRepository.save(payment);

        registration.setPayment_status("paid");
        registrationRepository.save(registration);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedPayment);
    }

    // Update an existing payment
    @PutMapping("/{id}")
    public ResponseEntity<Payment> updatePayment(@PathVariable Long id, @RequestBody Payment paymentDetails) {
        Optional<Payment> optionalPayment = paymentRepository.findById(id);
        if (optionalPayment.isPresent()) {
            Payment payment = optionalPayment.get();
            // Update fields
            payment.setRegistration_id(paymentDetails.getRegistration_id());
            payment.setAmount(paymentDetails.getAmount());
            payment.setCurrency(paymentDetails.getCurrency());
            payment.setReceipt_file(paymentDetails.getReceipt_file());
            payment.setStatus(paymentDetails.getStatus());
            // Note: paid_at is typically not updated, as it's a timestamp for when the payment was made

            Payment updatedPayment = paymentRepository.save(payment);
            return ResponseEntity.ok(updatedPayment);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a payment
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePayment(@PathVariable Long id) {
        if (paymentRepository.existsById(id)) {
            paymentRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}