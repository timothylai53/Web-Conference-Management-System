package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Discussion;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DiscussionController.class)
@Import({TokenService.class, Ownership.class})
class DiscussionAccessTest {

    // Reviewer 30 (user 3) is assigned paper 1; user 8 is a reviewer with no assignment; user 5 is the Chair
    private static final long REVIEWER_USER = 3L;
    private static final long OTHER_REVIEWER_USER = 8L;
    private static final long CHAIR_USER = 5L;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private DiscussionRepository discussionRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    private Discussion message(long id, long paperId, long participantId, String text) {
        Discussion d = new Discussion();
        d.setDiscussion_id(id);
        d.setPaper_id(paperId);
        d.setParticipant_id(participantId);
        d.setMessage(text);
        d.setPosted_at(Timestamp.valueOf("2026-12-31 10:00:00"));
        return d;
    }

    @BeforeEach
    void setUp() {
        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(REVIEWER_USER);
        when(reviewerRepository.findByUserId(REVIEWER_USER)).thenReturn(Optional.of(reviewer));

        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setAssignment_id(100L);
        assignment.setPaper_id(1L);
        assignment.setReviewer_id(30L);
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(assignment));

        User user = new User();
        user.setUser_id(REVIEWER_USER);
        user.setFirst_name("Rita");
        user.setLast_name("Reviewer");
        when(userRepository.findAllById(any())).thenReturn(List.of(user));

        when(discussionRepository.findByPaperId(1L)).thenReturn(List.of(message(7L, 1L, REVIEWER_USER, "Method looks weak")));
        when(discussionRepository.findById(7L)).thenReturn(Optional.of(message(7L, 1L, REVIEWER_USER, "Method looks weak")));
        when(discussionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void anAssignedReviewerReadsThePapersThreadWithNames() throws Exception {
        mvc.perform(get("/api/discussions/paper/1").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].message").value("Method looks weak"))
                .andExpect(jsonPath("$[0].participant_name").value("Rita Reviewer"));
    }

    @Test
    void aReviewerNotAssignedToThePaperCannotReadOrPost() throws Exception {
        mvc.perform(get("/api/discussions/paper/1").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/discussions").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1,\"message\":\"hi\"}"))
                .andExpect(status().isForbidden());
        verify(discussionRepository, never()).save(any());
    }

    @Test
    void authorsCannotSeeTheReviewersDiscussion() throws Exception {
        mvc.perform(get("/api/discussions/paper/1").header("Authorization", as(20L, "Author")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aPostIsSignedAndDatedByTheServer() throws Exception {
        mvc.perform(post("/api/discussions").header("Authorization", as(REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":1,\"participant_id\":99,\"message\":\"Agree with R2\",\"posted_at\":\"2001-01-01T00:00:00Z\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Discussion> saved = ArgumentCaptor.forClass(Discussion.class);
        verify(discussionRepository).save(saved.capture());
        assertThat(saved.getValue().getParticipant_id()).isEqualTo(REVIEWER_USER);
        assertThat(saved.getValue().getPosted_at().toInstant()).isAfter(Timestamp.valueOf("2026-01-01 00:00:00").toInstant());
    }

    @Test
    void anEmptyMessageIsRejected() throws Exception {
        mvc.perform(post("/api/discussions").header("Authorization", as(REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1,\"message\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theChairCanJoinAnyPapersDiscussion() throws Exception {
        mvc.perform(post("/api/discussions").header("Authorization", as(CHAIR_USER, "Chair"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1,\"message\":\"Please converge\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void onlyThePosterEditsAMessageAndTheChairCanRemoveIt() throws Exception {
        mvc.perform(put("/api/discussions/7").header("Authorization", as(CHAIR_USER, "Chair"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"changed\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/discussions/7").header("Authorization", as(REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"Method is fine actually\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Method is fine actually"));
        mvc.perform(delete("/api/discussions/7").header("Authorization", as(CHAIR_USER, "Chair")))
                .andExpect(status().isNoContent());
    }

    @Test
    void listingEveryDiscussionIsForTheChair() throws Exception {
        mvc.perform(get("/api/discussions").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/discussions").header("Authorization", as(CHAIR_USER, "Chair")))
                .andExpect(status().isOk());
    }
}
