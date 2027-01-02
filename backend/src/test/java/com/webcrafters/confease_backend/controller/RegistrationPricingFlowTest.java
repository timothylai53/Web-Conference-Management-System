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

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The price used to be worked out only in the browser and sent with the payment
@WebMvcTest({RegistrationController.class, PaymentController.class})
@Import({TokenService.class, Ownership.class, RegistrationPricing.class})
class RegistrationPricingFlowTest {

    private static final long USER = 4L;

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

    private String user() {
        return "Bearer " + tokens.issue(USER, "Author");
    }

    private Conference conferenceStartsInDays(int days) {
        Conference c = new Conference();
        c.setConference_id(1L);
        c.setStart_date(Date.valueOf(LocalDate.now().plusDays(days)));
        when(conferenceRepository.findById(1L)).thenReturn(Optional.of(c));
        return c;
    }

    private Registration registration(String type, boolean earlyBird, String paymentStatus) {
        Registration r = new Registration();
        r.setRegistration_id(20L);
        r.setUser_id(USER);
        r.setConference_id(1L);
        r.setRegistration_type(type);
        r.setEarly_bird(earlyBird);
        r.setPayment_status(paymentStatus);
        return r;
    }

    private Registration createRegistration(String body) throws Exception {
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));
        mvc.perform(post("/api/registrations").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        ArgumentCaptor<Registration> saved = ArgumentCaptor.forClass(Registration.class);
        verify(registrationRepository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void aNewRegistrationIsPendingAndDated() throws Exception {
        conferenceStartsInDays(60);
        Registration saved = createRegistration(
                "{\"conference_id\":1,\"registration_type\":\"professional\",\"early_bird\":true,\"payment_status\":\"paid\"}");

        assertThat(saved.getPayment_status()).isEqualTo("pending");
        assertThat(saved.getRegistered_at()).isNotNull();
        assertThat(saved.getRegistration_type()).isEqualTo("attendee");
        assertThat(saved.getEarly_bird()).isTrue();
    }

    @Test
    void earlyBirdIsRefusedCloseToTheConference() throws Exception {
        conferenceStartsInDays(10);
        Registration saved = createRegistration(
                "{\"conference_id\":1,\"registration_type\":\"student\",\"early_bird\":true}");

        assertThat(saved.getEarly_bird()).isFalse();
    }

    @Test
    void thePaymentAmountComesFromTheServer() throws Exception {
        Registration reg = registration("student", true, "pending");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(reg));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/payments").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_id\":20,\"amount\":1,\"currency\":\"USD\",\"receipt_file\":\"r.pdf\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(70.0))
                .andExpect(jsonPath("$.currency").value("MYR"))
                .andExpect(jsonPath("$.status").value("paid"));

        // Paying marks the registration paid; the browser no longer does that itself
        assertThat(reg.getPayment_status()).isEqualTo("paid");
        verify(registrationRepository).save(reg);
    }

    @Test
    void aRegistrationCannotBePaidTwice() throws Exception {
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(registration("student", false, "paid")));

        mvc.perform(post("/api/payments").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_id\":20}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This registration is already paid"));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void anAttendeeCannotMarkTheirOwnRegistrationPaid() throws Exception {
        Registration reg = registration("student", false, "pending");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(reg));
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payment_status\":\"paid\"}"))
                .andExpect(status().isOk());

        assertThat(reg.getPayment_status()).isEqualTo("pending");
    }

    @Test
    void anyoneLoggedInCanSeeThePriceList() throws Exception {
        mvc.perform(get("/api/registrations/prices").header("Authorization", user()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("MYR"))
                .andExpect(jsonPath("$.student").value(100.0))
                .andExpect(jsonPath("$.attendee").value(250.0))
                .andExpect(jsonPath("$.earlyBirdDiscount").value(30.0));
    }


    // The form asked for dietary requirements but they were never stored
    @Test
    void aRegistrationKeepsItsDietaryRequirements() throws Exception {
        conferenceStartsInDays(60);
        Registration saved = createRegistration(
                "{\"conference_id\":1,\"registration_type\":\"student\",\"dietary_requirements\":\"  Vegetarian, no nuts  \"}");

        assertThat(saved.getDietary_requirements()).isEqualTo("Vegetarian, no nuts");
    }

    @Test
    void blankDietaryRequirementsAreStoredAsNone() throws Exception {
        conferenceStartsInDays(60);
        Registration saved = createRegistration(
                "{\"conference_id\":1,\"registration_type\":\"student\",\"dietary_requirements\":\"   \"}");

        assertThat(saved.getDietary_requirements()).isNull();
    }

    @Test
    void overlongDietaryRequirementsAreRefused() throws Exception {
        conferenceStartsInDays(60);
        mvc.perform(post("/api/registrations").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"conference_id\":1,\"dietary_requirements\":\"" + "x".repeat(256) + "\"}"))
                .andExpect(status().isBadRequest());
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void theOwnerCanChangeTheirDietaryRequirements() throws Exception {
        Registration existing = registration("student", false, "pending");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(existing));
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"dietary_requirements\":\"Halal\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dietary_requirements").value("Halal"));
    }

    // Deleting a paid registration hit the payment's foreign key and returned 500
    @Test
    void aPaidRegistrationCannotBeCancelled() throws Exception {
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(registration("student", false, "paid")));

        mvc.perform(delete("/api/registrations/20").header("Authorization", user()))
                .andExpect(status().isConflict())
                // the page shows this text, so it must be in the response
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("contact the conference chair")));
        verify(registrationRepository, never()).deleteById(any());
    }

    private org.springframework.test.web.servlet.ResultActions register(String body) throws Exception {
        return mvc.perform(post("/api/registrations").header("Authorization", user())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // The conference form says its dates control the workflow, but registration never looked at them
    @Test
    void registrationIsRefusedAfterTheRegistrationDeadline() throws Exception {
        conferenceStartsInDays(60).setRegistration_deadline(Date.valueOf(LocalDate.now().minusDays(1)));

        register("{\"conference_id\":1,\"registration_type\":\"student\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("closed")));
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void aFinishedConferenceTakesNoRegistrations() throws Exception {
        conferenceStartsInDays(60).setStatus("completed");

        register("{\"conference_id\":1,\"registration_type\":\"student\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("closed")));
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void registrationNeedsAConferenceThatExists() throws Exception {
        when(conferenceRepository.findById(9L)).thenReturn(Optional.empty());

        register("{\"conference_id\":9,\"registration_type\":\"student\"}")
                .andExpect(status().isBadRequest());
        verify(registrationRepository, never()).save(any());
    }

    // A second registration for the same conference meant a second fee
    @Test
    void aUserCannotRegisterTwiceForTheSameConference() throws Exception {
        conferenceStartsInDays(60);
        when(registrationRepository.findByUser_id(USER)).thenReturn(List.of(registration("student", false, "pending")));

        register("{\"conference_id\":1,\"registration_type\":\"attendee\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already registered")));
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void aCancelledRegistrationDoesNotStopANewOne() throws Exception {
        conferenceStartsInDays(60);
        when(registrationRepository.findByUser_id(USER)).thenReturn(List.of(registration("student", false, "cancelled")));

        Registration saved = createRegistration("{\"conference_id\":1,\"registration_type\":\"student\"}");
        assertThat(saved.getConference_id()).isEqualTo(1L);
    }

    // Paying the student fee and then switching to a professional registration kept the lower price
    @Test
    void aPaidRegistrationKeepsItsTypeAndEarlyBird() throws Exception {
        Registration paid = registration("student", true, "paid");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(paid));

        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"registration_type\":\"attendee\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"early_bird\":false}"))
                .andExpect(status().isConflict());

        assertThat(paid.getRegistration_type()).isEqualTo("student");
        assertThat(paid.getEarly_bird()).isTrue();
        verify(registrationRepository, never()).save(any());
    }

    @Test
    void aPaidRegistrationCanStillChangeItsDietaryRequirements() throws Exception {
        Registration paid = registration("student", false, "paid");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(paid));
        when(registrationRepository.save(any(Registration.class))).thenAnswer(inv -> inv.getArgument(0));

        // Sending the unchanged type along is fine
        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"registration_type\":\"student\",\"dietary_requirements\":\"Halal\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dietary_requirements").value("Halal"));
    }

    @Test
    void aRegistrationCannotMoveToAConferenceWhoseRegistrationHasClosed() throws Exception {
        Registration pending = registration("student", false, "pending");
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(pending));
        Conference closed = new Conference();
        closed.setConference_id(2L);
        closed.setStatus("completed");
        when(conferenceRepository.findById(2L)).thenReturn(Optional.of(closed));

        mvc.perform(put("/api/registrations/20").header("Authorization", user())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"conference_id\":2}"))
                .andExpect(status().isConflict());
        assertThat(pending.getConference_id()).isEqualTo(1L);
    }

    @Test
    void anUnpaidRegistrationCanBeCancelledByItsOwner() throws Exception {
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(registration("student", false, "pending")));

        mvc.perform(delete("/api/registrations/20").header("Authorization", user()))
                .andExpect(status().isNoContent());
        verify(registrationRepository).deleteById(20L);
    }
}
