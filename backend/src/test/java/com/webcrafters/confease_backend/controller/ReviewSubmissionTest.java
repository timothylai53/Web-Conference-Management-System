package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.ReviewScore;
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

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Reviewer 30 (user 3) submits a review for assignment 100; criteria 1-4 exist. */
@WebMvcTest(ReviewController.class)
@Import({TokenService.class, Ownership.class, ConferenceDeadlines.class})
class ReviewSubmissionTest {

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

    private final ReviewAssignment assignment = new ReviewAssignment();

    @BeforeEach
    void setUp() {
        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(3L);
        when(reviewerRepository.findByUserId(3L)).thenReturn(Optional.of(reviewer));

        assignment.setAssignment_id(100L);
        assignment.setPaper_id(1L);
        assignment.setReviewer_id(30L);
        assignment.setStatus("pending");
        when(reviewAssignmentRepository.findById(100L)).thenReturn(Optional.of(assignment));
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(assignment));

        when(scoreCriterionRepository.existsById(anyInt())).thenAnswer(i -> (Integer) i.getArgument(0) <= 4);
        when(reviewRepository.save(any(Review.class))).thenAnswer(i -> {
            Review r = i.getArgument(0);
            r.setReview_id(60L);
            return r;
        });
        when(reviewScoreRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private String reviewer() {
        return "Bearer " + tokens.issue(3L, "Reviewer");
    }

    @Test
    void theCriterionScoresAndConfidenceAreSavedWithTheReview() throws Exception {
        mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"overall_score\":75,\"recommendation\":\"accept\",\"confidence\":4,"
                                + "\"scores\":[{\"criterion_id\":1,\"score\":10},{\"criterion_id\":2,\"score\":5}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.confidence").value(4))
                .andExpect(jsonPath("$.overall_score").value(75.0));

        ArgumentCaptor<ReviewScore> scores = ArgumentCaptor.forClass(ReviewScore.class);
        verify(reviewScoreRepository, times(2)).save(scores.capture());
        assertThat(scores.getAllValues()).extracting(ReviewScore::getReview_id).containsOnly(60L);
        assertThat(scores.getAllValues()).extracting(ReviewScore::getCriterion_id).containsExactly(1, 2);
        assertThat(scores.getAllValues()).extracting(ReviewScore::getScore).containsExactly(10.0, 5.0);
    }

    @Test
    void theReviewerIsTheOneTheAssignmentIsFor() throws Exception {
        mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"reviewer_id\":99,\"overall_score\":50,\"recommendation\":\"reject\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Review> saved = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(saved.capture());
        assertThat(saved.getValue().getReviewer_id()).isEqualTo(30L);
    }

    @Test
    void scoresOutsideTheirRangeAreRefused() throws Exception {
        String[] bad = {
                "{\"assignment_id\":100,\"overall_score\":120,\"recommendation\":\"accept\"}",
                "{\"assignment_id\":100,\"overall_score\":-1,\"recommendation\":\"accept\"}",
                "{\"assignment_id\":100,\"overall_score\":70,\"recommendation\":\"accept\",\"confidence\":6}",
                "{\"assignment_id\":100,\"overall_score\":70,\"recommendation\":\"accept\",\"scores\":[{\"criterion_id\":1,\"score\":11}]}",
                "{\"assignment_id\":100,\"overall_score\":70,\"recommendation\":\"accept\",\"scores\":[{\"criterion_id\":9,\"score\":5}]}"
        };
        for (String body : bad) {
            mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(reviewRepository, never()).save(any());
        verify(reviewScoreRepository, never()).save(any());
    }

    @Test
    void deletingAReviewRemovesItsCriterionScoresFirst() throws Exception {
        Review review = new Review();
        review.setReview_id(7L);
        review.setAssignment_id(100L);
        review.setReviewer_id(30L);
        when(reviewRepository.findById(7L)).thenReturn(Optional.of(review));

        mvc.perform(delete("/api/reviews/7").header("Authorization", reviewer())).andExpect(status().isNoContent());

        org.mockito.InOrder order = inOrder(reviewScoreRepository, reviewRepository);
        order.verify(reviewScoreRepository).deleteByReviewId(7L);
        order.verify(reviewRepository).deleteById(7L);
    }

    // Each extra review counted again in the majority vote, so one reviewer could decide a paper alone
    @Test
    void anAssignmentTakesOneReviewOnly() throws Exception {
        assignment.setStatus("reviewed");

        mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"overall_score\":10,\"recommendation\":\"reject\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already")));
        verify(reviewRepository, never()).save(any());
    }

    // Otherwise a reviewer who deleted their review could never send a new one
    @Test
    void deletingAReviewReopensItsAssignment() throws Exception {
        assignment.setStatus("reviewed");
        Review review = new Review();
        review.setReview_id(7L);
        review.setAssignment_id(100L);
        review.setReviewer_id(30L);
        when(reviewRepository.findById(7L)).thenReturn(Optional.of(review));

        mvc.perform(delete("/api/reviews/7").header("Authorization", reviewer())).andExpect(status().isNoContent());

        assertThat(assignment.getStatus()).isEqualTo("pending");
        verify(reviewAssignmentRepository).save(assignment);
    }

    private Review existingReview() {
        Review review = new Review();
        review.setReview_id(7L);
        review.setAssignment_id(100L);
        review.setReviewer_id(30L);
        review.setRound_number(1);
        review.setRecommendation("reject");
        when(reviewRepository.findById(7L)).thenReturn(Optional.of(review));
        return review;
    }

    // Editing let the body name another reviewer and skipped the score checks
    @Test
    void editingAReviewKeepsItsReviewerAssignmentAndRound() throws Exception {
        Review review = existingReview();

        mvc.perform(put("/api/reviews/7").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"reviewer_id\":99,\"round_number\":5,\"overall_score\":80,\"recommendation\":\"accept\"}"))
                .andExpect(status().isOk());

        assertThat(review.getReviewer_id()).isEqualTo(30L);
        assertThat(review.getAssignment_id()).isEqualTo(100L);
        assertThat(review.getRound_number()).isEqualTo(1);
        assertThat(review.getRecommendation()).isEqualTo("accept");
    }

    @Test
    void editingAReviewChecksItsScores() throws Exception {
        existingReview();

        mvc.perform(put("/api/reviews/7").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"overall_score\":120,\"recommendation\":\"accept\"}"))
                .andExpect(status().isBadRequest());
        verify(reviewRepository, never()).save(any());
    }

    private static Date yesterday() {
        return Date.valueOf(LocalDate.now().minusDays(1));
    }

    @Test
    void noReviewAfterItsAssignmentsDueDate() throws Exception {
        assignment.setDue_date(yesterday());

        mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"overall_score\":50,\"recommendation\":\"reject\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The review deadline for this paper has passed"));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void withoutADueDateTheConferencesReviewDeadlineApplies() throws Exception {
        Paper paper = new Paper();
        paper.setPaper_id(1L);
        paper.setConference_id(2L);
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        Conference conference = new Conference();
        conference.setReview_deadline(yesterday());
        when(conferenceRepository.findById(2L)).thenReturn(Optional.of(conference));

        mvc.perform(post("/api/reviews").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"overall_score\":50,\"recommendation\":\"reject\"}"))
                .andExpect(status().isConflict());
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void aReviewCantBeChangedAfterItsDueDate() throws Exception {
        existingReview();
        assignment.setDue_date(yesterday());

        mvc.perform(put("/api/reviews/7").header("Authorization", reviewer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"overall_score\":80,\"recommendation\":\"accept\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The review deadline for this paper has passed"));
        verify(reviewRepository, never()).save(any());
    }
}
