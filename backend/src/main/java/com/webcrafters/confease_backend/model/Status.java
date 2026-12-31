package com.webcrafters.confease_backend.model;

import java.util.Locale;

/**
 * Status values exactly as the MySQL ENUM columns in sql/01-cms_create.sql define them.
 * MySQL in strict mode rejects anything else, so setters pass values through these helpers.
 */
public final class Status {

    private Status() {
    }

    /** paper.status */
    public static final class Paper {
        public static final String SUBMITTED = "submitted";
        public static final String UNDER_REVIEW = "under_review";
        public static final String ACCEPTED = "accepted";
        public static final String REJECTED = "rejected";

        private Paper() {
        }
    }

    /** review_assignment.status */
    public static final class Assignment {
        public static final String PENDING = "pending";
        public static final String REVIEWED = "reviewed";
        public static final String CONFLICT = "conflict";

        private Assignment() {
        }
    }

    /** review.recommendation */
    public static final class Recommendation {
        public static final String ACCEPT = "accept";
        public static final String MINOR_REVISION = "minor_revision";
        public static final String MAJOR_REVISION = "major_revision";
        public static final String REJECT = "reject";

        private Recommendation() {
        }
    }

    /** "Under Review" / "UNDER_REVIEW" -> "under_review" */
    static String normalise(String value) {
        if (value == null) {
            return null;
        }
        return value.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    static String assignment(String value) {
        String v = normalise(value);
        // Older code marked a finished review "Completed"
        return "completed".equals(v) ? Assignment.REVIEWED : v;
    }

    static String recommendation(String value) {
        String v = normalise(value);
        if ("accepted".equals(v)) {
            return Recommendation.ACCEPT;
        }
        if ("rejected".equals(v)) {
            return Recommendation.REJECT;
        }
        return v;
    }
}
