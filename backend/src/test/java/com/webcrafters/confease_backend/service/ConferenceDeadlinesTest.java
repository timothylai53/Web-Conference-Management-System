package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Conference;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ConferenceDeadlinesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 3, 1);
    private final ConferenceDeadlines deadlines = new ConferenceDeadlines(
            Clock.fixed(TODAY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));

    private static Conference withDeadlines(LocalDate submission, LocalDate late) {
        Conference c = new Conference();
        c.setSubmission_deadline(submission == null ? null : Date.valueOf(submission));
        c.setLate_submission_deadline(late == null ? null : Date.valueOf(late));
        return c;
    }

    @Test
    void submissionsStayOpenUntilTheEndOfTheDeadlineDay() {
        assertThat(deadlines.submissionsOpen(withDeadlines(null, null))).isTrue();
        assertThat(deadlines.submissionsOpen(withDeadlines(TODAY, null))).isTrue();
        assertThat(deadlines.submissionsOpen(withDeadlines(TODAY.minusDays(1), null))).isFalse();
    }

    @Test
    void theLateDeadlineExtendsTheSubmissionDeadline() {
        assertThat(deadlines.submissionsOpen(withDeadlines(TODAY.minusDays(5), TODAY))).isTrue();
        assertThat(deadlines.submissionsOpen(withDeadlines(TODAY.minusDays(5), TODAY.minusDays(1)))).isFalse();
        // A late deadline on its own is the last day too
        assertThat(deadlines.submissionsOpen(withDeadlines(null, TODAY.minusDays(1)))).isFalse();
    }

    @Test
    void aFinishedOrMissingConferenceTakesNoPapers() {
        Conference finished = withDeadlines(null, null);
        finished.setStatus("completed");
        assertThat(deadlines.submissionsOpen(finished)).isFalse();
        assertThat(deadlines.submissionsOpen(null)).isFalse();
    }

    @Test
    void aReviewIsDueByTheEndOfItsAssignmentsDueDay() {
        Conference conference = new Conference();
        conference.setReview_deadline(Date.valueOf(TODAY.minusDays(10)));
        // The due date the Chair gave the assignment comes first
        assertThat(deadlines.reviewsOpen(conference, Date.valueOf(TODAY))).isTrue();
        assertThat(deadlines.reviewsOpen(conference, Date.valueOf(TODAY.minusDays(1)))).isFalse();
    }

    @Test
    void withoutADueDateTheConferencesReviewDeadlineApplies() {
        Conference conference = new Conference();
        assertThat(deadlines.reviewsOpen(conference, null)).isTrue();
        conference.setReview_deadline(Date.valueOf(TODAY));
        assertThat(deadlines.reviewsOpen(conference, null)).isTrue();
        conference.setReview_deadline(Date.valueOf(TODAY.minusDays(1)));
        assertThat(deadlines.reviewsOpen(conference, null)).isFalse();
        // A paper without a conference is held to its due date only
        assertThat(deadlines.reviewsOpen(null, null)).isTrue();
    }

    @Test
    void rebuttalsCloseAfterTheRebuttalDeadlineDay() {
        Conference conference = new Conference();
        assertThat(deadlines.rebuttalsOpen(conference)).isTrue();
        conference.setRebuttal_deadline(Date.valueOf(TODAY));
        assertThat(deadlines.rebuttalsOpen(conference)).isTrue();
        conference.setRebuttal_deadline(Date.valueOf(TODAY.minusDays(1)));
        assertThat(deadlines.rebuttalsOpen(conference)).isFalse();
        assertThat(deadlines.rebuttalsOpen(null)).isTrue();
    }

    @Test
    void aFinishedConferenceTakesNoReviewsOrRebuttals() {
        Conference finished = new Conference();
        finished.setStatus("completed");
        assertThat(deadlines.reviewsOpen(finished, Date.valueOf(TODAY))).isFalse();
        assertThat(deadlines.rebuttalsOpen(finished)).isFalse();
    }
}
