package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Paper 1 has two assignments: 100 (being reviewed now) and 101
@WebMvcTest(ReviewController.class)
@Import({TokenService.class, Ownership.class, ConferenceDeadlines.class})
class ReviewDecisionTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private ConferenceRepository conferenceRepository;
    @MockitoBean
    private ReviewRepository reviewRepository;
    @MockitoBean
    private ReviewScoreRepository reviewScoreRepository;
    @MockitoBean
    private ScoreCriterionRepository scoreCriterionRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;

    private final ReviewAssignment current = assignment(100L, "pending");
    private final ReviewAssignment other = assignment(101L, "pending");
    private final Paper paper = new Paper();

    private static ReviewAssignment assignment(long id, String status) {
        ReviewAssignment a = new ReviewAssignment();
        a.setAssignment_id(id);
        a.setPaper_id(1L);
        a.setStatus(status);
        return a;
    }

    private static Review review(long assignmentId, String recommendation) {
        Review r = new Review();
        r.setAssignment_id(assignmentId);
        r.setRecommendation(recommendation);
        return r;
    }

    private static Review review(long assignmentId, String recommendation, int round) {
        Review r = review(assignmentId, recommendation);
        r.setRound_number(round);
        return r;
    }

    @BeforeEach
    void setUp() {
        paper.setPaper_id(1L);
        paper.setStatus("under_review");
        when(reviewAssignmentRepository.findById(100L)).thenReturn(Optional.of(current));
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(current, other));
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void submit(String recommendation) throws Exception {
        mvc.perform(post("/api/reviews").header("Authorization", "Bearer " + tokens.issue(2L, "Chair"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"recommendation\":\"" + recommendation + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.recommendation").value(recommendation.toLowerCase().startsWith("accept") ? "accept" : "reject"));
    }

    @Test
    void submittingAReviewMarksTheAssignmentReviewed() throws Exception {
        submit("Accepted");

        assertThat(current.getStatus()).isEqualTo("reviewed");
        // The other reviewer has not finished, so the paper stays under review
        assertThat(paper.getStatus()).isEqualTo("under_review");
    }

    @Test
    void thePaperIsAcceptedWhenMostReviewersAccept() throws Exception {
        other.setStatus("reviewed");
        when(reviewRepository.findByAssignmentIdIn(anyList()))
                .thenReturn(List.of(review(100L, "accept"), review(101L, "accept")));

        submit("accept");

        assertThat(paper.getStatus()).isEqualTo("accepted");
    }

    @Test
    void aTieLeavesThePaperUnderReviewForTheChair() throws Exception {
        other.setStatus("reviewed");
        when(reviewRepository.findByAssignmentIdIn(anyList()))
                .thenReturn(List.of(review(100L, "reject"), review(101L, "accept")));

        submit("reject");

        assertThat(paper.getStatus()).isEqualTo("under_review");
    }

    // An amended paper goes back to review as version 2; the first round's verdicts were still counted
    @Test
    void aResubmittedPaperIsDecidedByTheNewRoundOnly() throws Exception {
        paper.setVersion(2);
        other.setStatus("reviewed");
        when(reviewRepository.findByAssignmentIdIn(anyList()))
                .thenReturn(List.of(review(101L, "reject", 1), review(100L, "accept", 2)));

        submit("accept");

        assertThat(paper.getStatus()).isEqualTo("accepted");
    }

    // The grading page always sends round 1
    @Test
    void aReviewBelongsToTheRoundOfThePapersCurrentVersion() throws Exception {
        paper.setVersion(2);

        submit("accept");

        org.mockito.ArgumentCaptor<Review> saved = org.mockito.ArgumentCaptor.forClass(Review.class);
        org.mockito.Mockito.verify(reviewRepository).save(saved.capture());
        assertThat(saved.getValue().getRound_number()).isEqualTo(2);
    }
}
