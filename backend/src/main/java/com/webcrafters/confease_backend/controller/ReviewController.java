package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewScore;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Status;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.ReviewRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.ReviewScoreRepository;
import com.webcrafters.confease_backend.repository.ScoreCriterionRepository;
import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/reviews")
@CrossOrigin(origins = "http://localhost:4200")
public class ReviewController {

    @Autowired
    private ReviewRepository reviewRepository;
    
    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;
    
    @Autowired
    private PaperRepository paperRepository;

    @Autowired
    private Ownership ownership;

    @Autowired
    private ReviewScoreRepository reviewScoreRepository;

    @Autowired
    private ScoreCriterionRepository scoreCriterionRepository;

    @Autowired
    private ConferenceRepository conferenceRepository;

    @Autowired
    private ConferenceDeadlines conferenceDeadlines;

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    /** Overall 0-100 (what the grading page sends), each criterion 0-10 for a known criterion, confidence 1-5. */
    private void checkScores(Review review) {
        Double overall = review.getOverall_score();
        require(overall == null || (overall >= 0 && overall <= 100), "The overall score must be between 0 and 100");
        Integer confidence = review.getConfidence();
        require(confidence == null || (confidence >= 1 && confidence <= 5), "Confidence must be between 1 and 5");
        if (review.getScores() != null) {
            for (ReviewScore s : review.getScores()) {
                require(s.getScore() != null && s.getScore() >= 0 && s.getScore() <= 10, "Each criterion is scored from 0 to 10");
                require(s.getCriterion_id() != null && scoreCriterionRepository.existsById(s.getCriterion_id()), "Unknown score criterion");
            }
        }
    }

    /** Reviews are taken until the assignment's due date, or the conference's review deadline when it has none. */
    private void checkReviewDeadline(ReviewAssignment assignment) {
        Conference conference = Optional.ofNullable(assignment.getPaper_id())
                .flatMap(paperRepository::findById)
                .map(Paper::getConference_id)
                .flatMap(conferenceRepository::findById)
                .orElse(null);
        if (!conferenceDeadlines.reviewsOpen(conference, assignment.getDue_date())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The review deadline for this paper has passed");
        }
    }

    /** The review round is the paper's version: an amended paper is reviewed afresh. */
    private static int round(Integer number) {
        return number == null ? 1 : number;
    }

    // Get all reviews
    // Reviewers see only their own reviews; the Chair sees every one
    @GetMapping
    public ResponseEntity<List<Review>> getAllReviews(AuthUser currentUser) {
        List<Review> reviews = reviewRepository.findAll().stream()
                .filter(r -> ownership.isReviewer(currentUser, r.getReviewer_id()))
                .toList();
        return ResponseEntity.ok(reviews);
    }

    // Get review by ID
    @GetMapping("/{id}")
    public ResponseEntity<Review> getReviewById(@PathVariable Long id, AuthUser currentUser) {
        Optional<Review> review = reviewRepository.findById(id);
        if (review.isPresent()) {
            Ownership.require(ownership.isReviewer(currentUser, review.get().getReviewer_id()));
            return ResponseEntity.ok(review.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Create a new review
    @PostMapping
    @Transactional
    public ResponseEntity<Review> createReview(@RequestBody Review review, AuthUser currentUser) {
        Ownership.require(ownership.ownsAssignment(currentUser, review.getAssignment_id()));
        checkScores(review);
        Optional<ReviewAssignment> forAssignment = reviewAssignmentRepository.findById(review.getAssignment_id());
        // A second review would count twice in the decision below
        if (forAssignment.isPresent() && Status.Assignment.REVIEWED.equals(forAssignment.get().getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already sent your review for this paper");
        }
        forAssignment.ifPresent(this::checkReviewDeadline);
        // The review belongs to the reviewer of the assignment, whatever the body says
        forAssignment.ifPresent(a -> review.setReviewer_id(a.getReviewer_id()));
        forAssignment.flatMap(a -> paperRepository.findById(a.getPaper_id()))
                .ifPresent(p -> review.setRound_number(round(p.getVersion())));
        List<ReviewScore> scores = review.getScores();
        Review savedReview = reviewRepository.save(review);
        if (scores != null) {
            for (ReviewScore s : scores) {
                s.setReview_id(savedReview.getReview_id());
                reviewScoreRepository.save(s);
            }
            savedReview.setScores(scores);
        }
        
        // Mark the assignment reviewed
        Long paperId = null;
        if (savedReview.getAssignment_id() != null) {
            Optional<ReviewAssignment> assignmentOpt = reviewAssignmentRepository.findById(savedReview.getAssignment_id());
            if (assignmentOpt.isPresent()) {
                ReviewAssignment assignment = assignmentOpt.get();
                assignment.setStatus(Status.Assignment.REVIEWED);
                reviewAssignmentRepository.save(assignment);
                paperId = assignment.getPaper_id();
            }
        }
        
        // Check if all reviews for this paper are completed and update paper status
        if (paperId != null) {
            List<ReviewAssignment> paperAssignments = reviewAssignmentRepository.findByPaperId(paperId);
            boolean allCompleted = paperAssignments.stream()
                .allMatch(a -> Status.Assignment.REVIEWED.equals(a.getStatus()));
            
            if (allCompleted && !paperAssignments.isEmpty()) {
                Optional<Paper> paperOpt = paperRepository.findById(paperId);
                if (paperOpt.isPresent()) {
                    Paper paper = paperOpt.get();
                    
                    // This round's reviews decide; an amended paper's earlier verdicts were for the old version
                    List<Review> paperReviews = reviewRepository.findByAssignmentIdIn(
                        paperAssignments.stream()
                            .map(ReviewAssignment::getAssignment_id)
                            .collect(java.util.stream.Collectors.toList())
                    ).stream()
                        .filter(r -> round(r.getRound_number()) == round(paper.getVersion()))
                        .toList();
                    
                    // Count accepted vs rejected recommendations
                    long acceptedCount = paperReviews.stream()
                        .filter(r -> Status.Recommendation.ACCEPT.equals(r.getRecommendation()))
                        .count();
                    long rejectedCount = paperReviews.stream()
                        .filter(r -> Status.Recommendation.REJECT.equals(r.getRecommendation()))
                        .count();
                    
                    // Set paper status based on majority decision
                    if (acceptedCount > rejectedCount) {
                        paper.setStatus(Status.Paper.ACCEPTED);
                    } else if (rejectedCount > acceptedCount) {
                        paper.setStatus(Status.Paper.REJECTED);
                    } else {
                        // Tie: stays under review for the Chair to decide
                        paper.setStatus(Status.Paper.UNDER_REVIEW);
                    }
                    
                    paperRepository.save(paper);
                }
            }
        }
        
        return ResponseEntity.status(HttpStatus.CREATED).body(savedReview);
    }

    // Update an existing review
    @PutMapping("/{id}")
    public ResponseEntity<Review> updateReview(@PathVariable Long id, @RequestBody Review reviewDetails, AuthUser currentUser) {
        Optional<Review> optionalReview = reviewRepository.findById(id);
        if (optionalReview.isPresent()) {
            Review review = optionalReview.get();
            Ownership.require(ownership.ownsAssignment(currentUser, review.getAssignment_id()));
            checkScores(reviewDetails);
            if (review.getAssignment_id() != null) {
                reviewAssignmentRepository.findById(review.getAssignment_id()).ifPresent(this::checkReviewDeadline);
            }
            // The review stays with its assignment, reviewer and round; only what it says changes
            review.setOverall_score(reviewDetails.getOverall_score());
            review.setConfidence(reviewDetails.getConfidence());
            review.setComments_to_author(reviewDetails.getComments_to_author());
            review.setComments_to_chair(reviewDetails.getComments_to_chair());
            review.setRecommendation(reviewDetails.getRecommendation());
            review.setAttachment(reviewDetails.getAttachment());
            // Note: reviewed_at is typically not updated, as it's a timestamp for when the review was submitted

            Review updatedReview = reviewRepository.save(review);
            return ResponseEntity.ok(updatedReview);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a review
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteReview(@PathVariable Long id, AuthUser currentUser) {
        Optional<Review> review = reviewRepository.findById(id);
        if (review.isPresent()) {
            Ownership.require(ownership.isReviewer(currentUser, review.get().getReviewer_id()));
            // The criterion scores belong to the review
            reviewScoreRepository.deleteByReviewId(id);
            reviewRepository.deleteById(id);
            // The reviewer can send a new one
            Long assignmentId = review.get().getAssignment_id();
            if (assignmentId != null) {
                reviewAssignmentRepository.findById(assignmentId).ifPresent(a -> {
                    a.setStatus(Status.Assignment.PENDING);
                    reviewAssignmentRepository.save(a);
                });
            }
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}