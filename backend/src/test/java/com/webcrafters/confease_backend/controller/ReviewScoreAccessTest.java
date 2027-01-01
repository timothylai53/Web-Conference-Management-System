package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewScore;
import com.webcrafters.confease_backend.model.ReviewScoreId;
import com.webcrafters.confease_backend.repository.ReviewRepository;
import com.webcrafters.confease_backend.repository.ReviewScoreRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Review 50 was written by reviewer 30 (user 3). */
@WebMvcTest(ReviewScoreController.class)
@Import({TokenService.class, Ownership.class})
class ReviewScoreAccessTest extends PaperAccessFixture {

    @MockitoBean
    ReviewScoreRepository reviewScoreRepository;
    @MockitoBean
    ReviewRepository reviewRepository;

    private static ReviewScoreId id(long reviewId, int criterionId) {
        ReviewScoreId id = new ReviewScoreId();
        id.setReview_id(reviewId);
        id.setCriterion_id(criterionId);
        return id;
    }

    @BeforeEach
    void setUp() {
        Review review = new Review();
        review.setReview_id(50L);
        review.setReviewer_id(30L);
        when(reviewRepository.findById(50L)).thenReturn(Optional.of(review));
        when(reviewRepository.findById(51L)).thenReturn(Optional.empty());

        ReviewScore score = new ReviewScore();
        score.setReview_id(50L);
        score.setCriterion_id(2);
        score.setScore(6.0);
        when(reviewScoreRepository.findById(id(50L, 2))).thenReturn(Optional.of(score));
        when(reviewScoreRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void theReviewerWhoWroteTheReviewChangesItsScores() throws Exception {
        mvc.perform(put("/api/review-scores/50/2").header("Authorization", reviewer(ASSIGNED_REVIEWER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":8}"))
                .andExpect(status().isOk());

        ArgumentCaptor<ReviewScore> saved = ArgumentCaptor.forClass(ReviewScore.class);
        verify(reviewScoreRepository).save(saved.capture());
        assertThat(saved.getValue().getScore()).isEqualTo(8.0);
        assertThat(saved.getValue().getReview_id()).isEqualTo(50L);
    }

    @Test
    void anotherReviewerCantTouchThem() throws Exception {
        String other = reviewer(OTHER_REVIEWER);
        mvc.perform(get("/api/review-scores/50/2").header("Authorization", other)).andExpect(status().isForbidden());
        mvc.perform(put("/api/review-scores/50/2").header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/review-scores").header("Authorization", other)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"review_id\":50,\"criterion_id\":3,\"score\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/review-scores/50/2").header("Authorization", other)).andExpect(status().isForbidden());
        verify(reviewScoreRepository, never()).save(any());
        verify(reviewScoreRepository, never()).deleteById(any());
    }

    @Test
    void theChairCanReadScoresAndListThemAll() throws Exception {
        mvc.perform(get("/api/review-scores/50/2").header("Authorization", chair())).andExpect(status().isOk());
        mvc.perform(get("/api/review-scores").header("Authorization", chair())).andExpect(status().isOk());
        mvc.perform(get("/api/review-scores").header("Authorization", reviewer(ASSIGNED_REVIEWER))).andExpect(status().isForbidden());
    }

    @Test
    void scoresNeedAnExistingReview() throws Exception {
        mvc.perform(post("/api/review-scores").header("Authorization", reviewer(ASSIGNED_REVIEWER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"review_id\":51,\"criterion_id\":3,\"score\":5}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/review-scores").header("Authorization", reviewer(ASSIGNED_REVIEWER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"review_id\":50,\"criterion_id\":3,\"score\":5}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/review-scores/50/9").header("Authorization", chair())).andExpect(status().isNotFound());
    }
}
