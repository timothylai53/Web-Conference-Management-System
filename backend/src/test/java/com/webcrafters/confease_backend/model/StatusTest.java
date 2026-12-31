package com.webcrafters.confease_backend.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// The status columns are MySQL ENUMs; anything outside them is rejected in strict mode
class StatusTest {

    @Test
    void paperStatusesAreStoredAsTheDatabaseValues() {
        Paper paper = new Paper();
        paper.setStatus("Under Review");
        assertThat(paper.getStatus()).isEqualTo(Status.Paper.UNDER_REVIEW);
        paper.setStatus("Submitted");
        assertThat(paper.getStatus()).isEqualTo("submitted");
        paper.setStatus("Accepted");
        assertThat(paper.getStatus()).isEqualTo("accepted");
    }

    @Test
    void assignmentStatusesAreStoredAsTheDatabaseValues() {
        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setStatus("Pending");
        assertThat(assignment.getStatus()).isEqualTo(Status.Assignment.PENDING);
        // Older code called a finished review "Completed"
        assignment.setStatus("Completed");
        assertThat(assignment.getStatus()).isEqualTo(Status.Assignment.REVIEWED);
    }

    @Test
    void recommendationsAreStoredAsTheDatabaseValues() {
        Review review = new Review();
        review.setRecommendation("Accepted");
        assertThat(review.getRecommendation()).isEqualTo(Status.Recommendation.ACCEPT);
        review.setRecommendation("Rejected");
        assertThat(review.getRecommendation()).isEqualTo("reject");
        review.setRecommendation("Minor Revision");
        assertThat(review.getRecommendation()).isEqualTo("minor_revision");
    }

    @Test
    void missingValuesStayMissing() {
        Paper paper = new Paper();
        paper.setStatus(null);
        assertThat(paper.getStatus()).isNull();
    }
}
