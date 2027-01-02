package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Status;
import com.webcrafters.confease_backend.model.Track;
import com.webcrafters.confease_backend.repository.AuthorRepository;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.PaperKeywordRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.TrackRepository;
import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import com.webcrafters.confease_backend.service.UploadedFiles;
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

    @Autowired
    private TrackRepository trackRepository;

    @Autowired
    private ConferenceRepository conferenceRepository;

    @Autowired
    private ConferenceDeadlines deadlines;

    @Autowired
    private UploadedFiles uploadedFiles;

    // The paper's conference is its track's conference, whatever the request says
    private Track track(Long trackId) {
        Track track = trackId == null ? null : trackRepository.findById(trackId).orElse(null);
        if (track == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a track");
        }
        return track;
    }

    private static boolean given(String value) {
        return value != null && !value.isBlank();
    }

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
        Track track = track(paper.getTrack_id());
        paper.setConference_id(track.getConference_id());
        if (!deadlines.submissionsOpen(track.getConference_id() == null ? null
                : conferenceRepository.findById(track.getConference_id()).orElse(null))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Submissions for this conference have closed");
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
            uploadedFiles.deleteIfUnused(paper.get().getSubmission_file());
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
            
            // Update paper with amended content; what the request leaves out stays as it was
            if (given(amendedPaper.getTitle())) paper.setTitle(amendedPaper.getTitle());
            if (amendedPaper.getAbstractText() != null) paper.setAbstractText(amendedPaper.getAbstractText());
            if (amendedPaper.getTrack_id() != null) {
                Track track = track(amendedPaper.getTrack_id());
                paper.setTrack_id(track.getTrack_id());
                paper.setConference_id(track.getConference_id());
            }
            // The page sends no file when the author keeps the current one
            String replacedFile = null;
            if (given(amendedPaper.getSubmission_file())) {
                if (!amendedPaper.getSubmission_file().equals(paper.getSubmission_file())) {
                    replacedFile = paper.getSubmission_file();
                }
                paper.setSubmission_file(amendedPaper.getSubmission_file());
                paper.setFile_type(amendedPaper.getFile_type());
            }
            
            // Increment version
            paper.setVersion(paper.getVersion() != null ? paper.getVersion() + 1 : 2);
            
            // Reset status to Submitted for re-review
            paper.setStatus(Status.Paper.SUBMITTED);
            
            // Update last_updated timestamp (handled automatically by database)
            
            Paper updatedPaper = paperRepository.save(paper);
            // The old version's file isn't linked from anything any more
            if (replacedFile != null) {
                uploadedFiles.deleteIfUnused(replacedFile);
            }
            return ResponseEntity.ok(updatedPaper);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}