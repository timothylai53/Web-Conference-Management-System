package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.PaperKeyword;
import com.webcrafters.confease_backend.model.PaperKeywordId;
import com.webcrafters.confease_backend.repository.PaperKeywordRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/** Links between a paper and its keywords. The paper's owner tags it; whoever may see the paper may see its tags. */
@RestController
@RequestMapping("/api/paper-keywords")
@CrossOrigin(origins = "http://localhost:4200")
public class PaperKeywordController {

    private final PaperKeywordRepository paperKeywordRepository;
    private final PaperRepository paperRepository;
    private final Ownership ownership;

    public PaperKeywordController(PaperKeywordRepository paperKeywordRepository, PaperRepository paperRepository, Ownership ownership) {
        this.paperKeywordRepository = paperKeywordRepository;
        this.paperRepository = paperRepository;
        this.ownership = ownership;
    }

    private static PaperKeywordId idOf(Long paperId, Integer keywordId) {
        PaperKeywordId id = new PaperKeywordId();
        id.setPaper_id(paperId);
        id.setKeyword_id(keywordId);
        return id;
    }

    private Optional<Paper> paper(Long paperId) {
        return paperId == null ? Optional.empty() : paperRepository.findById(paperId);
    }

    // Get all paper keywords
    @GetMapping
    public ResponseEntity<List<PaperKeyword>> getAllPaperKeywords(AuthUser currentUser) {
        Ownership.require(currentUser.hasAnyRole(AuthUser.CHAIR));
        return ResponseEntity.ok(paperKeywordRepository.findAll());
    }

    // Get paper keyword by composite ID (paper_id and keyword_id)
    @GetMapping("/{paperId}/{keywordId}")
    public ResponseEntity<PaperKeyword> getPaperKeywordById(@PathVariable Long paperId, @PathVariable Integer keywordId, AuthUser currentUser) {
        Ownership.require(paper(paperId).map(p -> ownership.canViewPaper(currentUser, p)).orElse(currentUser.hasAnyRole(AuthUser.CHAIR)));
        return paperKeywordRepository.findById(idOf(paperId, keywordId))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Create a new paper keyword
    @PostMapping
    public ResponseEntity<PaperKeyword> createPaperKeyword(@RequestBody PaperKeyword paperKeyword, AuthUser currentUser) {
        Paper paper = paper(paperKeyword.getPaper_id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown paper"));
        Ownership.require(ownership.ownsPaper(currentUser, paper));
        return ResponseEntity.status(HttpStatus.CREATED).body(paperKeywordRepository.save(paperKeyword));
    }

    // The link has no fields besides its key, so there is nothing to change; kept for the API's shape
    @PutMapping("/{paperId}/{keywordId}")
    public ResponseEntity<PaperKeyword> updatePaperKeyword(@PathVariable Long paperId, @PathVariable Integer keywordId, AuthUser currentUser) {
        Ownership.require(paper(paperId).map(p -> ownership.ownsPaper(currentUser, p)).orElse(currentUser.hasAnyRole(AuthUser.CHAIR)));
        return paperKeywordRepository.findById(idOf(paperId, keywordId))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Delete a paper keyword
    @DeleteMapping("/{paperId}/{keywordId}")
    public ResponseEntity<Void> deletePaperKeyword(@PathVariable Long paperId, @PathVariable Integer keywordId, AuthUser currentUser) {
        Ownership.require(paper(paperId).map(p -> ownership.ownsPaper(currentUser, p)).orElse(currentUser.hasAnyRole(AuthUser.CHAIR)));
        PaperKeywordId id = idOf(paperId, keywordId);
        if (!paperKeywordRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        paperKeywordRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
