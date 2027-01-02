package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Rebuttal;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.RebuttalRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

/**
 * An author's reply to the reviews of their paper. The paper's owner writes it; the Chair and
 * the paper's reviewers can read it.
 */
@RestController
@RequestMapping("/api/rebuttals")
@CrossOrigin(origins = "http://localhost:4200")
public class RebuttalController {

    private final RebuttalRepository rebuttalRepository;
    private final PaperRepository paperRepository;
    private final Ownership ownership;
    private final ConferenceRepository conferenceRepository;
    private final ConferenceDeadlines conferenceDeadlines;

    public RebuttalController(RebuttalRepository rebuttalRepository, PaperRepository paperRepository, Ownership ownership,
                              ConferenceRepository conferenceRepository, ConferenceDeadlines conferenceDeadlines) {
        this.rebuttalRepository = rebuttalRepository;
        this.paperRepository = paperRepository;
        this.ownership = ownership;
        this.conferenceRepository = conferenceRepository;
        this.conferenceDeadlines = conferenceDeadlines;
    }

    /** Rebuttals are taken until the end of the paper's conference's rebuttal deadline. */
    private void checkRebuttalDeadline(Long paperId) {
        Conference conference = Optional.ofNullable(paperId)
                .flatMap(paperRepository::findById)
                .map(Paper::getConference_id)
                .flatMap(conferenceRepository::findById)
                .orElse(null);
        if (!conferenceDeadlines.rebuttalsOpen(conference)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The rebuttal deadline for this conference has passed");
        }
    }

    private boolean canRead(AuthUser user, Rebuttal rebuttal) {
        if (user.isSelfOr(rebuttal.getAuthor_id(), AuthUser.CHAIR)) {
            return true;
        }
        Paper paper = rebuttal.getPaper_id() == null ? null : paperRepository.findById(rebuttal.getPaper_id()).orElse(null);
        return paper != null && ownership.canViewPaper(user, paper);
    }

    // Get all rebuttals
    @GetMapping
    public ResponseEntity<List<Rebuttal>> getAllRebuttals(AuthUser currentUser) {
        Ownership.require(currentUser.hasAnyRole(AuthUser.CHAIR));
        return ResponseEntity.ok(rebuttalRepository.findAll());
    }

    // Get rebuttal by ID
    @GetMapping("/{id}")
    public ResponseEntity<Rebuttal> getRebuttalById(@PathVariable Long id, AuthUser currentUser) {
        Optional<Rebuttal> rebuttal = rebuttalRepository.findById(id);
        if (rebuttal.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Ownership.require(canRead(currentUser, rebuttal.get()));
        return ResponseEntity.ok(rebuttal.get());
    }

    // Create a new rebuttal: only for your own paper, signed and dated by the server
    @PostMapping
    public ResponseEntity<Rebuttal> createRebuttal(@RequestBody Rebuttal rebuttal, AuthUser currentUser) {
        Paper paper = rebuttal.getPaper_id() == null ? null : paperRepository.findById(rebuttal.getPaper_id()).orElse(null);
        if (paper == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown paper");
        }
        Ownership.require(ownership.ownsPaper(currentUser, paper));
        checkRebuttalDeadline(paper.getPaper_id());
        rebuttal.setRebuttal_id(null);
        rebuttal.setAuthor_id(currentUser.userId());
        rebuttal.setSubmitted_at(new Timestamp(System.currentTimeMillis()));
        return ResponseEntity.status(HttpStatus.CREATED).body(rebuttalRepository.save(rebuttal));
    }

    // Update an existing rebuttal: its author changes the text and round; it stays on its paper
    @PutMapping("/{id}")
    public ResponseEntity<Rebuttal> updateRebuttal(@PathVariable Long id, @RequestBody Rebuttal rebuttalDetails, AuthUser currentUser) {
        Optional<Rebuttal> optionalRebuttal = rebuttalRepository.findById(id);
        if (optionalRebuttal.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Rebuttal rebuttal = optionalRebuttal.get();
        Ownership.require(currentUser.isSelfOr(rebuttal.getAuthor_id()));
        checkRebuttalDeadline(rebuttal.getPaper_id());
        if (rebuttalDetails.getReview_round() != null) {
            rebuttal.setReview_round(rebuttalDetails.getReview_round());
        }
        if (rebuttalDetails.getContent() != null) {
            rebuttal.setContent(rebuttalDetails.getContent());
        }
        return ResponseEntity.ok(rebuttalRepository.save(rebuttal));
    }

    // Delete a rebuttal
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRebuttal(@PathVariable Long id, AuthUser currentUser) {
        Optional<Rebuttal> rebuttal = rebuttalRepository.findById(id);
        if (rebuttal.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Ownership.require(currentUser.isSelfOr(rebuttal.get().getAuthor_id(), AuthUser.CHAIR));
        rebuttalRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
