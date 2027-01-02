package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Conference;
import org.springframework.stereotype.Component;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;

/** The Chair's conference dates, checked when authors act on them. */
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
        if (last == null) {
            return true;
        }
        LocalDate lastDay = new Date(last.getTime()).toLocalDate();
        return !LocalDate.now(clock).isAfter(lastDay);
    }
}
