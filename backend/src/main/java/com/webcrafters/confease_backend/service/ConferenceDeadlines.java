package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Conference;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;

/** The Chair's conference dates, checked when authors and reviewers act on them. */
@Component
public class ConferenceDeadlines {

    private final Clock clock;

    public ConferenceDeadlines() {
        this(Clock.systemDefaultZone());
    }

    ConferenceDeadlines(Clock clock) {
        this.clock = clock;
    }

    /**
     * New papers are taken until the end of the last submission day: the late submission deadline
     * if the Chair set one, otherwise the submission deadline. A finished conference takes none.
     */
    public boolean submissionsOpen(Conference conference) {
        if (conference == null || "completed".equals(conference.getStatus())) {
            return false;
        }
        java.util.Date last = conference.getLate_submission_deadline() != null
                ? conference.getLate_submission_deadline() : conference.getSubmission_deadline();
        return notPast(last);
    }

    /**
     * A review is taken until the end of the due date the Chair gave its assignment, or, when the
     * assignment has none, the conference's review deadline. A finished conference takes none.
     */
    public boolean reviewsOpen(Conference conference, java.util.Date assignmentDueDate) {
        if (finished(conference)) {
            return false;
        }
        if (assignmentDueDate != null) {
            return notPast(assignmentDueDate);
        }
        return conference == null || notPast(conference.getReview_deadline());
    }

    /** Rebuttals are taken until the end of the conference's rebuttal deadline; a finished conference takes none. */
    public boolean rebuttalsOpen(Conference conference) {
        if (finished(conference)) {
            return false;
        }
        return conference == null || notPast(conference.getRebuttal_deadline());
    }

    private static boolean finished(Conference conference) {
        return conference != null && "completed".equals(conference.getStatus());
    }

    /** No date means no deadline; otherwise the whole last day still counts. */
    private boolean notPast(java.util.Date lastDay) {
        if (lastDay == null) {
            return true;
        }
        return !LocalDate.now(clock).isAfter(new Date(lastDay.getTime()).toLocalDate());
    }
}
