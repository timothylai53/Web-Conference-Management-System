package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Status;
import com.webcrafters.confease_backend.repository.AuthorRepository;
import com.webcrafters.confease_backend.repository.PaperKeywordRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/papers")
@CrossOrigin(origins = "http://localhost:4200")
public class PaperController {

    @Autowired
    private PaperRepository paperRepository;

    @Autowired
    private Ownership ownership;

    @Autowired
    private ReviewAssignmentRepository reviewAssignmentRepository;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private PaperKeywordRepository paperKeywordRepository;

    // Get all papers
    @GetMapping
    public ResponseEntity<List<Paper>> getAllPapers() {
        List<Paper> papers = paperRepository.findAll();
        return ResponseEntity.ok(papers);
    }

    // Get paper by ID
    @GetMapping("/{id}")
    public ResponseEntity<Paper> getPaperById(@PathVariable Long id, AuthUser currentUser) {
        Optional<Paper> paper = paperRepository.findById(id);
        if (paper.isPresent()) {
            Ownership.require(ownership.canViewPaper(currentUser, paper.get()));
            return ResponseEntity.ok(paper.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Create a new paper
    @PostMapping
    public ResponseEntity<Paper> createPaper(@RequestBody Paper paper, AuthUser currentUser) {
        // Reviewers need something to read
        if (paper.getSubmission_file() == null || paper.getSubmission_file().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload the paper file");
        }
        // A new paper always belongs to the caller and starts as Submitted
        paper.setSubmitted_by(currentUser.userId());
        paper.setStatus(Status.Paper.SUBMITTED);
        Paper savedPaper = paperRepository.save(paper);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedPaper);
    }

    // Update an existing paper
    @PutMapping("/{id}")
    public ResponseEntity<Paper> updatePaper(@PathVariable Long id, @RequestBody Paper paperDetails) {
        Optional<Paper> optionalPaper = paperRepository.findById(id);
        if (optionalPaper.isPresent()) {
            Paper paper = optionalPaper.get();
            // Partial update: fields left out of the request keep their value.
            // The author (submitted_by) never changes here.
            if (paperDetails.getTrack_id() != null) paper.setTrack_id(paperDetails.getTrack_id());
            if (paperDetails.getTitle() != null) paper.setTitle(paperDetails.getTitle());
            if (paperDetails.getAbstractText() != null) paper.setAbstractText(paperDetails.getAbstractText());
            if (paperDetails.getSubmission_file() != null) paper.setSubmission_file(paperDetails.getSubmission_file());
            if (paperDetails.getFile_type() != null) paper.setFile_type(paperDetails.getFile_type());
            if (paperDetails.getVersion() != null) paper.setVersion(paperDetails.getVersion());
            if (paperDetails.getPlagiarism_score() != null) paper.setPlagiarism_score(paperDetails.getPlagiarism_score());
            if (paperDetails.getStatus() != null) paper.setStatus(paperDetails.getStatus());
            // Note: submitted_at and last_updated are typically not updated manually, as they are timestamps

            Paper updatedPaper = paperRepository.save(paper);
            return ResponseEntity.ok(updatedPaper);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a paper
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deletePaper(@PathVariable Long id, AuthUser currentUser) {
        Optional<Paper> paper = paperRepository.findById(id);
        if (paper.isPresent()) {
            Ownership.require(ownership.ownsPaper(currentUser, paper.get()));
            if (!reviewAssignmentRepository.findByPaperId(id).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This paper is already with its reviewers, so it can't be withdrawn; ask the Chair");
            }
            // The co-author and keyword rows belong to the paper, so they go with it
            authorRepository.deleteByPaperId(id);
            paperKeywordRepository.deleteByPaperId(id);
            paperRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Get papers by user ID (author's own papers)
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Paper>> getPapersByUserId(@PathVariable Long userId, AuthUser currentUser) {
        Ownership.require(currentUser.isSelfOr(userId, AuthUser.CHAIR));
        List<Paper> papers = paperRepository.findBySubmittedBy(userId);
        return ResponseEntity.ok(papers);
    }

    // Check if user has any accepted papers
    @GetMapping("/user/{userId}/has-accepted")
    public ResponseEntity<Boolean> userHasAcceptedPaper(@PathVariable Long userId, AuthUser currentUser) {
        Ownership.require(currentUser.isSelfOr(userId, AuthUser.CHAIR));
        List<Paper> papers = paperRepository.findBySubmittedBy(userId);
        boolean hasAccepted = papers.stream()
                .anyMatch(paper -> Status.Paper.ACCEPTED.equals(paper.getStatus()));
        return ResponseEntity.ok(hasAccepted);
    }

    // Amend and resubmit a rejected paper
    @PostMapping("/{id}/amend")
    public ResponseEntity<Paper> amendPaper(@PathVariable Long id, @RequestBody Paper amendedPaper, AuthUser currentUser) {
        Optional<Paper> optionalPaper = paperRepository.findById(id);
        if (optionalPaper.isPresent()) {
            Paper paper = optionalPaper.get();
            Ownership.require(ownership.ownsPaper(currentUser, paper));
            
            // Check if paper is rejected
            if (!Status.Paper.REJECTED.equals(paper.getStatus())) {
                return ResponseEntity.badRequest().build();
            }
            
            // Update paper with amended content
            paper.setTitle(amendedPaper.getTitle());
            paper.setAbstractText(amendedPaper.getAbstractText());
            paper.setTrack_id(amendedPaper.getTrack_id());
            paper.setSubmission_file(amendedPaper.getSubmission_file());
            paper.setFile_type(amendedPaper.getFile_type());
            
            // Increment version
            paper.setVersion(paper.getVersion() != null ? paper.getVersion() + 1 : 2);
            
            // Reset status to Submitted for re-review
            paper.setStatus(Status.Paper.SUBMITTED);
            
            // Update last_updated timestamp (handled automatically by database)
            
            Paper updatedPaper = paperRepository.save(paper);
            return ResponseEntity.ok(updatedPaper);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}