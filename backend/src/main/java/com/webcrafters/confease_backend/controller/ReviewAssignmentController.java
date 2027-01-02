package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.model.Status;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.ReviewerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RestController
@RequestMapping("/api/review-assignments")
@CrossOrigin(origins = "http://localhost:4200")
public class ReviewAssignmentController {

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private Ownership ownership;

    @Autowired
    private PaperRepository paperRepository;

    @Autowired
    private ReviewerRepository reviewerRepository;

    // Get all review assignments
    @GetMapping
    public ResponseEntity<List<ReviewAssignment>> getAllReviewAssignments() {
        List<ReviewAssignment> assignments = reviewAssignmentRepository.findAll();
        return ResponseEntity.ok(assignments);
    }

    // Get review assignment by ID
    @GetMapping("/{id}")
    public ResponseEntity<ReviewAssignment> getReviewAssignmentById(@PathVariable Long id, AuthUser currentUser) {
        Ownership.require(ownership.ownsAssignment(currentUser, id));
        Optional<ReviewAssignment> assignment = reviewAssignmentRepository.findById(id);
        if (assignment.isPresent()) {
            return ResponseEntity.ok(assignment.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Get review assignments by reviewer ID
    @GetMapping("/reviewer/{reviewerId}")
    public ResponseEntity<List<ReviewAssignment>> getReviewAssignmentsByReviewer(@PathVariable Long reviewerId, AuthUser currentUser) {
        Ownership.require(ownership.isReviewer(currentUser, reviewerId));
        List<ReviewAssignment> assignments = reviewAssignmentRepository.findByReviewerId(reviewerId);
        return ResponseEntity.ok(assignments);
    }

    // Create a new review assignment
    @PostMapping
    public ResponseEntity<ReviewAssignment> createReviewAssignment(@RequestBody ReviewAssignment assignment) {
        Paper paper = assignment.getPaper_id() == null ? null
                : paperRepository.findById(assignment.getPaper_id()).orElse(null);
        Reviewer reviewer = assignment.getReviewer_id() == null ? null
                : reviewerRepository.findById(assignment.getReviewer_id()).orElse(null);
        if (paper == null || reviewer == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a paper and a reviewer");
        }
        if (Objects.equals(reviewer.getUser_id(), paper.getSubmitted_by())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A reviewer can't review their own paper");
        }
        // A finished review doesn't count: an amended paper goes back to the same reviewers
        boolean open = reviewAssignmentRepository.findByPaperId(paper.getPaper_id()).stream()
                .anyMatch(a -> reviewer.getReviewer_id().equals(a.getReviewer_id())
                        && Status.Assignment.PENDING.equals(a.getStatus()));
        if (open) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This reviewer already has this paper to review");
        }
        // It becomes reviewed only when the review arrives
        assignment.setStatus(Status.Assignment.PENDING);
        assignment.setAssigned_at(new Timestamp(System.currentTimeMillis()));
        ReviewAssignment savedAssignment = reviewAssignmentRepository.save(assignment);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedAssignment);
    }

    // Update an existing review assignment
    @PutMapping("/{id}")
    public ResponseEntity<ReviewAssignment> updateReviewAssignment(@PathVariable Long id, @RequestBody ReviewAssignment assignmentDetails) {
        Optional<ReviewAssignment> optionalAssignment = reviewAssignmentRepository.findById(id);
        if (optionalAssignment.isPresent()) {
            ReviewAssignment assignment = optionalAssignment.get();
            assignment.setPaper_id(assignmentDetails.getPaper_id());
            assignment.setReviewer_id(assignmentDetails.getReviewer_id());
            assignment.setAssigned_at(assignmentDetails.getAssigned_at());
            assignment.setDue_date(assignmentDetails.getDue_date());
            assignment.setStatus(assignmentDetails.getStatus());
            ReviewAssignment updatedAssignment = reviewAssignmentRepository.save(assignment);
            return ResponseEntity.ok(updatedAssignment);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a review assignment
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReviewAssignment(@PathVariable Long id) {
        Optional<ReviewAssignment> assignment = reviewAssignmentRepository.findById(id);
        if (assignment.isPresent()) {
            // The review points at its assignment
            if (Status.Assignment.REVIEWED.equals(assignment.get().getStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This reviewer has already sent their review, so the assignment can't be removed");
            }
            reviewAssignmentRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}
