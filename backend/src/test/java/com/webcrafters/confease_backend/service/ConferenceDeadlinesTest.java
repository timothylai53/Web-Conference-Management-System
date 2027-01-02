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
}
