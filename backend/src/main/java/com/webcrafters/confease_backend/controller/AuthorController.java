package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Author;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.repository.AuthorRepository;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/** The author list of a paper. It belongs to whoever submitted the paper (and the Chair). */
@RestController
@RequestMapping("/api/author")
@CrossOrigin(origins = "http://localhost:4200")
public class AuthorController {

    private final AuthorRepository authorRepository;
    private final PaperRepository paperRepository;
    private final Ownership ownership;

    public AuthorController(AuthorRepository authorRepository, PaperRepository paperRepository, Ownership ownership) {
        this.authorRepository = authorRepository;
        this.paperRepository = paperRepository;
        this.ownership = ownership;
    }

    /** Owner of the paper or Chair/Admin; an author row without a known paper is Chair/Admin only. */
    private boolean ownsPaperOf(AuthUser user, Long paperId) {
        Optional<Paper> paper = paperId == null ? Optional.empty() : paperRepository.findById(paperId);
        return paper.map(p -> ownership.ownsPaper(user, p)).orElse(user.hasAnyRole(AuthUser.CHAIR));
    }

    @GetMapping
    public List<Author> getAll(AuthUser currentUser) {
        Ownership.require(currentUser.hasAnyRole(AuthUser.CHAIR));
        return authorRepository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Author> getById(@PathVariable Long id, AuthUser currentUser) {
        Optional<Author> author = authorRepository.findById(id);
        if (author.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Ownership.require(ownsPaperOf(currentUser, author.get().getPaper_id()));
        return ResponseEntity.ok(author.get());
    }

    @GetMapping("/paper/{paperId}")
    public ResponseEntity<List<Author>> getByPaperId(@PathVariable Long paperId, AuthUser currentUser) {
        Optional<Paper> paper = paperRepository.findById(paperId);
        if (paper.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Ownership.require(ownership.ownsPaper(currentUser, paper.get()));
        return ResponseEntity.ok(authorRepository.findByPaperId(paperId));
    }

    @PostMapping
    public ResponseEntity<Author> create(@RequestBody Author author, AuthUser currentUser) {
        Paper paper = author.getPaper_id() == null ? null : paperRepository.findById(author.getPaper_id()).orElse(null);
        if (paper == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown paper");
        }
        Ownership.require(ownership.ownsPaper(currentUser, paper));
        // Always a new row, so an id in the body can't overwrite someone else's author entry
        author.setAuthor_id(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(authorRepository.save(author));
    }

    // Changes the stored author; the paper it belongs to stays the same
    @PutMapping("/{id}")
    public ResponseEntity<Author> update(@PathVariable Long id, @RequestBody Author details, AuthUser currentUser) {
        Optional<Author> existing = authorRepository.findById(id);
        if (existing.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Author author = existing.get();
        Ownership.require(ownsPaperOf(currentUser, author.getPaper_id()));
        if (details.getUser_id() != null) {
            author.setUser_id(details.getUser_id());
        }
        if (details.getAuthor_order() != null) {
            author.setAuthor_order(details.getAuthor_order());
        }
        if (details.getIs_corresponding() != null) {
            author.setIs_corresponding(details.getIs_corresponding());
        }
        if (details.getFirst_name() != null) {
            author.setFirst_name(details.getFirst_name());
        }
        if (details.getLast_name() != null) {
            author.setLast_name(details.getLast_name());
        }
        if (details.getEmail() != null) {
            author.setEmail(details.getEmail());
        }
        if (details.getAffiliation() != null) {
            author.setAffiliation(details.getAffiliation());
        }
        return ResponseEntity.ok(authorRepository.save(author));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, AuthUser currentUser) {
        Optional<Author> author = authorRepository.findById(id);
        if (author.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Ownership.require(ownsPaperOf(currentUser, author.get().getPaper_id()));
        authorRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
