package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import static com.webcrafters.confease_backend.model.Status.Assignment;

/** The counts on the admin dashboard (Admin only, like every path AccessRules doesn't list). */
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "http://localhost:4200")
public class AdminSummaryController {

    /** Active conferences are the ones not yet completed (upcoming, ongoing or without a status). */
    public record Summary(long users, long papers, long pendingReviews, long activeConferences) {
    }

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaperRepository paperRepository;

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private ConferenceRepository conferenceRepository;

    @GetMapping("/summary")
    public ResponseEntity<Summary> getSummary() {
        return ResponseEntity.ok(new Summary(
                userRepository.count(),
                paperRepository.count(),
                reviewAssignmentRepository.countByStatus(Assignment.PENDING),
                conferenceRepository.countActive()));
    }
}
