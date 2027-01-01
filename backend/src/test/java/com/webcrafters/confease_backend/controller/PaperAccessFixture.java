package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.RegistrationRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.ReviewerRepository;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;

/**
 * Shared people and papers for the access tests of things that hang off a paper.
 * User 8 submitted paper 1; reviewer 30 (user 3) is assigned to it, reviewer 40 (user 4) is not;
 * user 20 is another author; user 5 is the Chair. Paper 99 doesn't exist.
 */
abstract class PaperAccessFixture {

    static final long OWNER = 8L;
    static final long OTHER_AUTHOR = 20L;
    static final long ASSIGNED_REVIEWER = 3L;
    static final long OTHER_REVIEWER = 4L;
    static final long CHAIR = 5L;

    @Autowired
    MockMvc mvc;
    @Autowired
    TokenService tokens;

    @MockitoBean
    PaperRepository paperRepository;
    @MockitoBean
    ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    ReviewerRepository reviewerRepository;
    @MockitoBean
    RegistrationRepository registrationRepository;

    String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    String author(long userId) {
        return as(userId, "Author");
    }

    String reviewer(long userId) {
        return as(userId, "Reviewer");
    }

    String chair() {
        return as(CHAIR, "Chair");
    }

    @BeforeEach
    void setUpPapers() {
        Paper paper = new Paper();
        paper.setPaper_id(1L);
        paper.setSubmitted_by(OWNER);
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.findById(99L)).thenReturn(Optional.empty());

        when(reviewerRepository.findByUserId(ASSIGNED_REVIEWER)).thenReturn(Optional.of(reviewer(30L, ASSIGNED_REVIEWER)));
        when(reviewerRepository.findByUserId(OTHER_REVIEWER)).thenReturn(Optional.of(reviewer(40L, OTHER_REVIEWER)));

        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setAssignment_id(100L);
        assignment.setPaper_id(1L);
        assignment.setReviewer_id(30L);
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(assignment));
    }

    private static Reviewer reviewer(long reviewerId, long userId) {
        Reviewer r = new Reviewer();
        r.setReviewer_id(reviewerId);
        r.setUser_id(userId);
        return r;
    }
}
