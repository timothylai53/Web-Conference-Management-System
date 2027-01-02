package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.ReviewerApplication;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReviewerApplicationController.class)
@Import({PasswordService.class, TokenService.class})
class ReviewerApplicationControllerTest {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @MockitoBean
    private ReviewerApplicationRepository applicationRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private RoleRepository roleRepository;
    @MockitoBean
    private UserRoleRepository userRoleRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;

    @Test
    void submittedApplicationStoresAHashNotThePlainPassword() throws Exception {
        when(userRepository.findByEmail("rev@test.com")).thenReturn(Optional.empty());
        when(applicationRepository.findByEmail("rev@test.com")).thenReturn(Optional.empty());
        when(applicationRepository.save(any(ReviewerApplication.class))).thenAnswer(inv -> {
            ReviewerApplication a = inv.getArgument(0);
            a.setApplication_id(1L);
            return a;
        });

        mvc.perform(post("/api/reviewer-applications/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rev@test.com\",\"password_hash\":\"secret123\",\"first_name\":\"Rev\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<ReviewerApplication> saved = ArgumentCaptor.forClass(ReviewerApplication.class);
        verify(applicationRepository).save(saved.capture());
        assertThat(bcrypt.matches("secret123", saved.getValue().getPassword_hash())).isTrue();
    }

    // The email column is unique, so a second row for the same email failed with an SQL error
    @Test
    void aRejectedApplicantCanApplyAgainOnTheSameApplication() throws Exception {
        ReviewerApplication rejected = new ReviewerApplication();
        rejected.setApplication_id(4L);
        rejected.setEmail("rev@test.com");
        rejected.setStatus(ReviewerApplication.ApplicationStatus.rejected);
        rejected.setReviewed_by(1L);
        rejected.setRejection_reason("Not enough experience");
        when(userRepository.findByEmail("rev@test.com")).thenReturn(Optional.empty());
        when(applicationRepository.findByEmail("rev@test.com")).thenReturn(Optional.of(rejected));
        when(applicationRepository.save(any(ReviewerApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/reviewer-applications/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rev@test.com\",\"password_hash\":\"secret123\",\"first_name\":\"Rev\",\"expertise_area\":\"HCI\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application_id").value(4));

        ArgumentCaptor<ReviewerApplication> saved = ArgumentCaptor.forClass(ReviewerApplication.class);
        verify(applicationRepository).save(saved.capture());
        ReviewerApplication again = saved.getValue();
        assertThat(again.getApplication_id()).isEqualTo(4L);
        assertThat(again.getStatus()).isEqualTo(ReviewerApplication.ApplicationStatus.pending);
        assertThat(again.getExpertise_area()).isEqualTo("HCI");
        assertThat(again.getReviewed_by()).isNull();
        assertThat(again.getRejection_reason()).isNull();
    }

    // user.email is unique: approving someone who signed up in the meantime failed with an SQL error
    @Test
    void approvingAnApplicantWhoAlreadyHasAnAccountSaysSoAndCreatesNothing() throws Exception {
        ReviewerApplication app = new ReviewerApplication();
        app.setApplication_id(1L);
        app.setEmail("rev@test.com");
        app.setPassword_hash(bcrypt.encode("secret123"));
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(userRepository.findByEmail("rev@test.com")).thenReturn(Optional.of(new User()));

        mvc.perform(post("/api/reviewer-applications/approve/1")
                        .header("Authorization", "Bearer " + tokens.issue(1L, "Admin")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already has an account")));

        verify(userRepository, never()).save(any());
        verify(reviewerRepository, never()).save(any());
    }

    @Test
    void anUnexpectedErrorDoesNotShowTheDatabaseMessage() throws Exception {
        when(userRepository.findByEmail("rev@test.com")).thenReturn(Optional.empty());
        when(applicationRepository.findByEmail("rev@test.com")).thenReturn(Optional.empty());
        when(applicationRepository.save(any(ReviewerApplication.class)))
                .thenThrow(new RuntimeException("could not execute statement [insert into reviewer_application ...]"));

        mvc.perform(post("/api/reviewer-applications/submit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rev@test.com\",\"password_hash\":\"secret123\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("insert into"))));
    }

    @Test
    void pendingApplicationsNeverIncludePasswords() throws Exception {
        ReviewerApplication app = new ReviewerApplication();
        app.setEmail("rev@test.com");
        app.setPassword_hash(bcrypt.encode("secret123"));
        when(applicationRepository.findByStatusOrderedBySubmittedAt(ReviewerApplication.ApplicationStatus.pending))
                .thenReturn(List.of(app));

        mvc.perform(get("/api/reviewer-applications/pending").header("Authorization", "Bearer " + tokens.issue(1L, "Admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("rev@test.com"))
                .andExpect(jsonPath("$[0].password_hash").doesNotExist());
    }

    // Applications submitted before hashing was added still hold plain text.
    @Test
    void approvingALegacyPlainTextApplicationCreatesAUserWithAHash() throws Exception {
        ReviewerApplication app = new ReviewerApplication();
        app.setApplication_id(1L);
        app.setEmail("rev@test.com");
        app.setPassword_hash("secret123");
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setUser_id(9L);
            return u;
        });
        when(roleRepository.findAll()).thenReturn(List.of());

        mvc.perform(post("/api/reviewer-applications/approve/1")
                        .header("Authorization", "Bearer " + tokens.issue(1L, "Admin")))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(bcrypt.matches("secret123", saved.getValue().getPassword_hash())).isTrue();
    }

    // Used to come from an ?adminUserId= parameter anyone could set
    @Test
    void rejectionRecordsTheLoggedInAdmin() throws Exception {
        ReviewerApplication app = new ReviewerApplication();
        app.setApplication_id(1L);
        app.setStatus(ReviewerApplication.ApplicationStatus.pending);
        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));

        mvc.perform(post("/api/reviewer-applications/reject/1").param("adminUserId", "99")
                        .header("Authorization", "Bearer " + tokens.issue(5L, "Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"no\"}"))
                .andExpect(status().isOk());

        assertThat(app.getReviewed_by()).isEqualTo(5L);
    }

    @Test
    void onlyAdminsCanSeeOrApproveApplications() throws Exception {
        mvc.perform(get("/api/reviewer-applications/pending")
                        .header("Authorization", "Bearer " + tokens.issue(2L, "Chair")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/reviewer-applications/approve/1")
                        .header("Authorization", "Bearer " + tokens.issue(4L, "Author")))
                .andExpect(status().isForbidden());
        verify(applicationRepository, never()).findById(any());
    }
}
