package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import com.webcrafters.confease_backend.model.Review;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.ReviewerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ReviewController.class, ReviewerController.class, ReviewAssignmentController.class})
@Import({TokenService.class, Ownership.class, ConferenceDeadlines.class})
class ReviewAccessTest {

    // Reviewer 30 belongs to user 3; assignment 100 gives reviewer 30 paper 1
    private static final long REVIEWER_USER = 3L;
    private static final long OTHER_REVIEWER_USER = 8L;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private ConferenceRepository conferenceRepository;
    @MockitoBean
    private ReviewRepository reviewRepository;
    @MockitoBean
    private ReviewScoreRepository reviewScoreRepository;
    @MockitoBean
    private ScoreCriterionRepository scoreCriterionRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private ReviewerService reviewerService;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    @BeforeEach
    void setUp() {
        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(REVIEWER_USER);
        when(reviewerRepository.findById(30L)).thenReturn(Optional.of(reviewer));
        when(reviewerRepository.findByUserId(REVIEWER_USER)).thenReturn(Optional.of(reviewer));

        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setAssignment_id(100L);
        assignment.setPaper_id(1L);
        assignment.setReviewer_id(30L);
        when(reviewAssignmentRepository.findById(100L)).thenReturn(Optional.of(assignment));
        when(reviewAssignmentRepository.findByReviewerId(30L)).thenReturn(List.of(assignment));
    }

    @Test
    void aReviewerCannotSubmitAReviewForAnAssignmentThatIsNotTheirs() throws Exception {
        mvc.perform(post("/api/reviews").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"recommendation\":\"Accepted\"}"))
                .andExpect(status().isForbidden());
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void theAssignedReviewerCanSubmitTheirReview() throws Exception {
        when(reviewRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/reviews").header("Authorization", as(REVIEWER_USER, "Reviewer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100,\"recommendation\":\"Accepted\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void aReviewerSeesOnlyTheirOwnAssignmentList() throws Exception {
        mvc.perform(get("/api/reviewers/30/assignments").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/reviewers/30/assignments").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reviewers/30/assignments").header("Authorization", as(2, "Chair")))
                .andExpect(status().isOk());
    }

    @Test
    void aReviewerSeesOnlyTheirOwnAssignment() throws Exception {
        mvc.perform(get("/api/review-assignments/100").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/review-assignments/100").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/review-assignments/reviewer/30").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
    }

    @Test
    void authorsCannotReview() throws Exception {
        mvc.perform(post("/api/reviews").header("Authorization", as(4, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignment_id\":100}"))
                .andExpect(status().isForbidden());
    }

    private static Review review(long id, long assignmentId, long reviewerId) {
        Review r = new Review();
        r.setReview_id(id);
        r.setAssignment_id(assignmentId);
        r.setReviewer_id(reviewerId);
        return r;
    }

    @Test
    void reviewersReadAndDeleteOnlyTheirOwnReviews() throws Exception {
        Review mine = review(7L, 100L, 30L);
        when(reviewRepository.findAll()).thenReturn(List.of(mine, review(8L, 101L, 31L)));
        when(reviewRepository.findById(7L)).thenReturn(Optional.of(mine));

        // The list holds only the reviewer's own reviews; the Chair sees every one
        mvc.perform(get("/api/reviews").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].review_id").value(7));
        mvc.perform(get("/api/reviews").header("Authorization", as(2, "Chair")))
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/api/reviews/7").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/reviews/7").header("Authorization", as(OTHER_REVIEWER_USER, "Reviewer")))
                .andExpect(status().isForbidden());
        verify(reviewRepository, never()).deleteById(any());

        mvc.perform(get("/api/reviews/7").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isOk());
    }
}
