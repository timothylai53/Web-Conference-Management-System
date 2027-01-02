package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Payment;
import com.webcrafters.confease_backend.model.Registration;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.RegistrationPricing;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({RegistrationController.class, PaymentController.class})
@Import({TokenService.class, Ownership.class, RegistrationPricing.class})
class RegistrationPaymentAccessTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private RegistrationRepository registrationRepository;
    @MockitoBean
    private PaymentRepository paymentRepository;
    @MockitoBean
    private ConferenceRepository conferenceRepository;
    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    private Registration registration(long id, long userId) {
        Registration r = new Registration();
        r.setRegistration_id(id);
        r.setUser_id(userId);
        r.setConference_id(1L);
        return r;
    }

    private Payment payment(long id, long registrationId) {
        Payment p = new Payment();
        p.setPayment_id(id);
        p.setRegistration_id(registrationId);
        p.setAmount(250.0);
        return p;
    }

    @Test
    void aRegistrationIsAlwaysForTheLoggedInUser() throws Exception {
        Conference conference = new Conference();
        conference.setConference_id(1L);
        when(conferenceRepository.findById(1L)).thenReturn(Optional.of(conference));
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/registrations").header("Authorization", as(4, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"user_id\":99,\"conference_id\":1,\"registration_type\":\"student\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Registration> saved = ArgumentCaptor.forClass(Registration.class);
        verify(registrationRepository).save(saved.capture());
        assertThat(saved.getValue().getUser_id()).isEqualTo(4L);
    }

    @Test
    void aUserCannotListSomeoneElsesRegistrations() throws Exception {
        mvc.perform(get("/api/registrations/user/5").header("Authorization", as(4, "Author")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aUserCannotChangeOrDeleteSomeoneElsesRegistration() throws Exception {
        when(registrationRepository.findById(10L)).thenReturn(Optional.of(registration(10L, 5L)));

        mvc.perform(put("/api/registrations/10").header("Authorization", as(4, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payment_status\":\"paid\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/registrations/10").header("Authorization", as(4, "Author")))
                .andExpect(status().isForbidden());
        verify(registrationRepository, never()).save(any());
        verify(registrationRepository, never()).deleteById(any());
    }

    // The registration page loads GET /api/payments and used to receive every user's payments
    @Test
    void listingPaymentsReturnsOnlyTheUsersOwnPayments() throws Exception {
        when(registrationRepository.findByUser_id(4L)).thenReturn(List.of(registration(10L, 4L)));
        when(paymentRepository.findAll()).thenReturn(List.of(payment(1L, 10L), payment(2L, 11L)));

        mvc.perform(get("/api/payments").header("Authorization", as(4, "Author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].payment_id").value(1));
    }

    @Test
    void anAdminSeesAllPayments() throws Exception {
        when(paymentRepository.findAll()).thenReturn(List.of(payment(1L, 10L), payment(2L, 11L)));

        mvc.perform(get("/api/payments").header("Authorization", as(1, "Admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aUserCannotPayForSomeoneElsesRegistration() throws Exception {
        when(registrationRepository.findById(11L)).thenReturn(Optional.of(registration(11L, 5L)));

        mvc.perform(post("/api/payments").header("Authorization", as(4, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_id\":11,\"amount\":1}"))
                .andExpect(status().isForbidden());
        verify(paymentRepository, never()).save(any());
    }

    // The 403 had Spring's bare body, so the page could only show "Http failure response ... 403"
    @Test
    void aRefusedPaymentSaysWhy() throws Exception {
        when(registrationRepository.findById(11L)).thenReturn(Optional.of(registration(11L, 5L)));

        mvc.perform(post("/api/payments").header("Authorization", as(4, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_id\":11}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You do not have access to this"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}
