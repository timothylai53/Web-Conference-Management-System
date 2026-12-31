package com.webcrafters.confease_backend.security;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.repository.RegistrationRepository;
import com.webcrafters.confease_backend.repository.ReviewAssignmentRepository;
import com.webcrafters.confease_backend.repository.ReviewerRepository;
import org.springframework.stereotype.Component;

import static com.webcrafters.confease_backend.security.AuthUser.CHAIR;

/** Ownership checks shared by the controllers. Admin passes all of them; Chair passes the paper and review ones. */
@Component
public class Ownership {

    private final RegistrationRepository registrationRepository;
    private final ReviewerRepository reviewerRepository;
    private final ReviewAssignmentRepository reviewAssignmentRepository;

    public Ownership(RegistrationRepository registrationRepository, ReviewerRepository reviewerRepository,
                     ReviewAssignmentRepository reviewAssignmentRepository) {
        this.registrationRepository = registrationRepository;
        this.reviewerRepository = reviewerRepository;
        this.reviewAssignmentRepository = reviewAssignmentRepository;
    }

    public static void require(boolean allowed) {
        if (!allowed) {
            throw new ForbiddenException();
        }
    }

    public boolean ownsPaper(AuthUser user, Paper paper) {
        return user.isSelfOr(paper.getSubmitted_by(), CHAIR);
    }

    /** Owner, Chair/Admin, or a reviewer assigned to this paper. */
    public boolean canViewPaper(AuthUser user, Paper paper) {
        if (ownsPaper(user, paper)) {
            return true;
        }
        Long reviewerId = reviewerIdOf(user);
        return reviewerId != null && reviewAssignmentRepository.findByPaperId(paper.getPaper_id()).stream()
                .anyMatch(a -> reviewerId.equals(a.getReviewer_id()));
    }

    /** Chair/Admin, or a reviewer assigned to this paper. Authors are left out: it is the reviewers' discussion. */
    public boolean canDiscussPaper(AuthUser user, Long paperId) {
        if (user.hasAnyRole(CHAIR)) {
            return true;
        }
        Long reviewerId = reviewerIdOf(user);
        return reviewerId != null && paperId != null && reviewAssignmentRepository.findByPaperId(paperId).stream()
                .anyMatch(a -> reviewerId.equals(a.getReviewer_id()));
    }

    public boolean ownsRegistration(AuthUser user, Long registrationId) {
        if (user.isAdmin()) {
            return true;
        }
        return registrationId != null && registrationRepository.findById(registrationId)
                .map(r -> user.userId().equals(r.getUser_id()))
                .orElse(false);
    }

    /** The reviewer profile itself, or Chair/Admin. */
    public boolean isReviewer(AuthUser user, Long reviewerId) {
        return user.hasAnyRole(CHAIR) || (reviewerId != null && reviewerId.equals(reviewerIdOf(user)));
    }

    /** The reviewer the assignment is for, or Chair/Admin. */
    public boolean ownsAssignment(AuthUser user, Long assignmentId) {
        if (user.hasAnyRole(CHAIR)) {
            return true;
        }
        return assignmentId != null && reviewAssignmentRepository.findById(assignmentId)
                .map(a -> isReviewer(user, a.getReviewer_id()))
                .orElse(false);
    }

    private Long reviewerIdOf(AuthUser user) {
        return reviewerRepository.findByUserId(user.userId()).map(Reviewer::getReviewer_id).orElse(null);
    }
}
