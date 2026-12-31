package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Discussion;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.repository.DiscussionRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.webcrafters.confease_backend.security.AuthUser.CHAIR;
import static com.webcrafters.confease_backend.security.Ownership.require;

/**
 * The reviewers' discussion of a paper. Only the Chair and the reviewers assigned to the paper
 * take part; the server records who posted and when.
 */
@RestController
@RequestMapping("/api/discussions")
@CrossOrigin(origins = "http://localhost:4200")
public class DiscussionController {

    /** A message with the poster's name, so the page doesn't have to look users up. */
    public record DiscussionMessage(Long discussion_id, Long paper_id, Long participant_id,
                                    String participant_name, String message, Timestamp posted_at) {
    }

    private final DiscussionRepository discussionRepository;
    private final UserRepository userRepository;
    private final Ownership ownership;

    public DiscussionController(DiscussionRepository discussionRepository, UserRepository userRepository,
                                Ownership ownership) {
        this.discussionRepository = discussionRepository;
        this.userRepository = userRepository;
        this.ownership = ownership;
    }

    // Every discussion: Chair/Admin only
    @GetMapping
    public List<DiscussionMessage> getAllDiscussions(AuthUser currentUser) {
        require(currentUser.hasAnyRole(CHAIR));
        return withNames(discussionRepository.findAll());
    }

    // One paper's thread, oldest first
    @GetMapping("/paper/{paperId}")
    public List<DiscussionMessage> getPaperDiscussion(@PathVariable Long paperId, AuthUser currentUser) {
        require(ownership.canDiscussPaper(currentUser, paperId));
        return withNames(discussionRepository.findByPaperId(paperId));
    }

    @GetMapping("/{id}")
    public DiscussionMessage getDiscussionById(@PathVariable Long id, AuthUser currentUser) {
        Discussion discussion = find(id);
        require(ownership.canDiscussPaper(currentUser, discussion.getPaper_id()));
        return withNames(List.of(discussion)).get(0);
    }

    // Post a message: only paper_id and message are taken from the request
    @PostMapping
    public ResponseEntity<DiscussionMessage> createDiscussion(@RequestBody Discussion request, AuthUser currentUser) {
        require(ownership.canDiscussPaper(currentUser, request.getPaper_id()));
        Discussion discussion = new Discussion();
        discussion.setPaper_id(request.getPaper_id());
        discussion.setParticipant_id(currentUser.userId());
        discussion.setMessage(checkedMessage(request.getMessage()));
        discussion.setPosted_at(new Timestamp(System.currentTimeMillis()));
        Discussion saved = discussionRepository.save(discussion);
        return ResponseEntity.status(HttpStatus.CREATED).body(withNames(List.of(saved)).get(0));
    }

    // Edit the text of your own message
    @PutMapping("/{id}")
    public DiscussionMessage updateDiscussion(@PathVariable Long id, @RequestBody Discussion request, AuthUser currentUser) {
        Discussion discussion = find(id);
        require(currentUser.userId().equals(discussion.getParticipant_id()) || currentUser.isAdmin());
        discussion.setMessage(checkedMessage(request.getMessage()));
        return withNames(List.of(discussionRepository.save(discussion))).get(0);
    }

    // Remove a message: its poster, or Chair/Admin
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDiscussion(@PathVariable Long id, AuthUser currentUser) {
        Discussion discussion = find(id);
        require(currentUser.isSelfOr(discussion.getParticipant_id(), CHAIR));
        discussionRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private Discussion find(Long id) {
        return discussionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Discussion not found"));
    }

    private static String checkedMessage(String message) {
        if (message == null || message.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message is empty");
        }
        return message.trim();
    }

    private List<DiscussionMessage> withNames(List<Discussion> discussions) {
        List<Long> userIds = discussions.stream().map(Discussion::getParticipant_id).filter(Objects::nonNull).distinct().toList();
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getUser_id, Function.identity()));
        return discussions.stream().map(d -> new DiscussionMessage(d.getDiscussion_id(), d.getPaper_id(),
                d.getParticipant_id(), nameOf(users.get(d.getParticipant_id())), d.getMessage(), d.getPosted_at())).toList();
    }

    private static String nameOf(User user) {
        if (user == null) {
            return "Unknown user";
        }
        String first = user.getFirst_name() == null ? "" : user.getFirst_name();
        String last = user.getLast_name() == null ? "" : user.getLast_name();
        return (first + " " + last).trim();
    }
}
