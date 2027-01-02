package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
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
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The Chair assigns reviewer 30 (user 3) to paper 1, which user 5 submitted. */
@WebMvcTest(ReviewAssignmentController.class)
@Import({TokenService.class, Ownership.class})
class ReviewAssignmentRulesTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;

    private final Paper paper = new Paper();

    @BeforeEach
    void setUp() {
        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(3L);
        when(reviewerRepository.findById(30L)).thenReturn(Optional.of(reviewer));
        paper.setPaper_id(1L);
        paper.setSubmitted_by(5L);
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(reviewAssignmentRepository.save(any(ReviewAssignment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private ResultActions assign(String body) throws Exception {
        return mvc.perform(post("/api/review-assignments").header("Authorization", "Bearer " + tokens.issue(2L, "Chair"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static ReviewAssignment existing(String status) {
        ReviewAssignment a = new ReviewAssignment();
        a.setAssignment_id(100L);
        a.setPaper_id(1L);
        a.setReviewer_id(30L);
        a.setStatus(status);
        return a;
    }

    @Test
    void aReviewerCannotBeAssignedTheirOwnPaper() throws Exception {
        paper.setSubmitted_by(3L);

        assign("{\"paper_id\":1,\"reviewer_id\":30}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("own paper")));
        verify(reviewAssignmentRepository, never()).save(any());
    }

    @Test
    void aReviewerIsNotGivenThePaperTwiceWhileTheFirstReviewIsOpen() throws Exception {
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(existing("pending")));

        assign("{\"paper_id\":1,\"reviewer_id\":30}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already")));
        verify(reviewAssignmentRepository, never()).save(any());
    }

    // After an amendment the paper goes back to its reviewers for a new round
    @Test
    void aReviewerWhoFinishedCanBeGivenTheAmendedPaperAgain() throws Exception {
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(existing("reviewed")));

        assign("{\"paper_id\":1,\"reviewer_id\":30}").andExpect(status().isCreated());
    }

    @Test
    void anAssignmentNeedsAPaperAndAReviewerThatExist() throws Exception {
        assign("{\"paper_id\":9,\"reviewer_id\":30}").andExpect(status().isBadRequest());
        assign("{\"paper_id\":1,\"reviewer_id\":99}").andExpect(status().isBadRequest());
        verify(reviewAssignmentRepository, never()).save(any());
    }

    // A "reviewed" assignment with no review in it would let the paper be decided without that reviewer
    @Test
    void aNewAssignmentIsAlwaysPending() throws Exception {
        assign("{\"paper_id\":1,\"reviewer_id\":30,\"status\":\"reviewed\"}").andExpect(status().isCreated());

        ArgumentCaptor<ReviewAssignment> saved = ArgumentCaptor.forClass(ReviewAssignment.class);
        verify(reviewAssignmentRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo("pending");
        assertThat(saved.getValue().getAssigned_at()).isNotNull();
    }

    // The review points at its assignment, so deleting it failed with a database error
    @Test
    void anAssignmentWithAReviewCannotBeRemoved() throws Exception {
        when(reviewAssignmentRepository.findById(100L)).thenReturn(Optional.of(existing("reviewed")));

        mvc.perform(delete("/api/review-assignments/100").header("Authorization", "Bearer " + tokens.issue(2L, "Chair")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already sent")));
        verify(reviewAssignmentRepository, never()).deleteById(any());
    }

    @Test
    void anOpenAssignmentCanBeRemoved() throws Exception {
        when(reviewAssignmentRepository.findById(100L)).thenReturn(Optional.of(existing("pending")));

        mvc.perform(delete("/api/review-assignments/100").header("Authorization", "Bearer " + tokens.issue(2L, "Chair")))
                .andExpect(status().isNoContent());
        verify(reviewAssignmentRepository).deleteById(100L);
    }
}
