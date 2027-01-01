package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The four numbers on the admin dashboard. */
@WebMvcTest(AdminSummaryController.class)
@Import(TokenService.class)
class AdminSummaryControllerTest extends ApiTestSupport {

    @MockitoBean
    UserRepository userRepository;
    @MockitoBean
    PaperRepository paperRepository;
    @MockitoBean
    ConferenceRepository conferenceRepository;

    @Test
    void countsUsersPapersPendingReviewsAndConferencesStillToCome() throws Exception {
        when(userRepository.count()).thenReturn(12L);
        when(paperRepository.count()).thenReturn(7L);
        when(reviewAssignmentRepository.countByStatus("pending")).thenReturn(3L);
        when(conferenceRepository.countByStatusNot("completed")).thenReturn(2L);

        mvc.perform(get("/api/admin/summary").header("Authorization", admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users").value(12))
                .andExpect(jsonPath("$.papers").value(7))
                .andExpect(jsonPath("$.pendingReviews").value(3))
                .andExpect(jsonPath("$.activeConferences").value(2));
    }

    @Test
    void onlyAdminsSeeTheSummary() throws Exception {
        mvc.perform(get("/api/admin/summary")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/summary").header("Authorization", chair())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/summary").header("Authorization", author())).andExpect(status().isForbidden());
    }
}
