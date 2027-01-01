package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewScore;
import com.webcrafters.confease_backend.model.ReviewScoreId;
import com.webcrafters.confease_backend.repository.ReviewRepository;
import com.webcrafters.confease_backend.repository.ReviewScoreRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/** Per-criterion scores of a review. Only the reviewer who wrote the review (or the Chair) may see or change them. */
@RestController
@RequestMapping("/api/review-scores")
@CrossOrigin(origins = "http://localhost:4200")
public class ReviewScoreController {

    private final ReviewScoreRepository reviewScoreRepository;
    private final ReviewRepository reviewRepository;
    private final Ownership ownership;

    public ReviewScoreController(ReviewScoreRepository reviewScoreRepository, ReviewRepository reviewRepository, Ownership ownership) {
        this.reviewScoreRepository = reviewScoreRepository;
        this.reviewRepository = reviewRepository;
        this.ownership = ownership;
    }

    private static ReviewScoreId idOf(Long reviewId, Integer criterionId) {
        ReviewScoreId id = new ReviewScoreId();
        id.setReview_id(reviewId);
        id.setCriterion_id(criterionId);
        return id;
    }

    /** The review's own reviewer or Chair/Admin; scores of an unknown review are Chair/Admin only. */
    private boolean wroteReview(AuthUser user, Long reviewId) {
        Optional<Review> review = reviewId == null ? Optional.empty() : reviewRepository.findById(reviewId);
        return review.map(r -> ownership.isReviewer(user, r.getReviewer_id())).orElse(user.hasAnyRole(AuthUser.CHAIR));
    }

    @GetMapping
    public ResponseEntity<List<ReviewScore>> getAllReviewScores(AuthUser currentUser) {
        Ownership.require(currentUser.hasAnyRole(AuthUser.CHAIR));
        return ResponseEntity.ok(reviewScoreRepository.findAll());
    }

    @GetMapping("/{reviewId}/{criterionId}")
    public ResponseEntity<ReviewScore> getReviewScoreById(@PathVariable Long reviewId, @PathVariable Integer criterionId,
                                                          AuthUser currentUser) {
        Ownership.require(wroteReview(currentUser, reviewId));
        return reviewScoreRepository.findById(idOf(reviewId, criterionId))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<ReviewScore> createReviewScore(@RequestBody ReviewScore reviewScore, AuthUser currentUser) {
        Review review = reviewScore.getReview_id() == null ? null : reviewRepository.findById(reviewScore.getReview_id()).orElse(null);
        if (review == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown review");
        }
        Ownership.require(ownership.isReviewer(currentUser, review.getReviewer_id()));
        return ResponseEntity.status(HttpStatus.CREATED).body(reviewScoreRepository.save(reviewScore));
    }

    // Only the score changes; the review and criterion are the key
    @PutMapping("/{reviewId}/{criterionId}")
    public ResponseEntity<ReviewScore> updateReviewScore(@PathVariable Long reviewId, @PathVariable Integer criterionId,
                                                         @RequestBody ReviewScore details, AuthUser currentUser) {
        Ownership.require(wroteReview(currentUser, reviewId));
        Optional<ReviewScore> existing = reviewScoreRepository.findById(idOf(reviewId, criterionId));
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ReviewScore score = existing.get();
        score.setScore(details.getScore());
        return ResponseEntity.ok(reviewScoreRepository.save(score));
    }

    @DeleteMapping("/{reviewId}/{criterionId}")
    public ResponseEntity<Void> deleteReviewScore(@PathVariable Long reviewId, @PathVariable Integer criterionId,
                                                  AuthUser currentUser) {
        Ownership.require(wroteReview(currentUser, reviewId));
        ReviewScoreId id = idOf(reviewId, criterionId);
        if (reviewScoreRepository.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        reviewScoreRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
