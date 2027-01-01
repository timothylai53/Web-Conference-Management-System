package com.webcrafters.confease_backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;

/** Input checks shared by the scheduling controllers; a failed check is a 400 with a readable message. */
final class Checks {

    private Checks() {
    }

    static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** When both times are given, the end must come strictly after the start. */
    static void endsAfterStart(Date start, Date end, String what) {
        if (start != null && end != null && !end.after(start)) {
            throw badRequest(what + " must end after it starts");
        }
    }

    /** When both dates are given, the end may be the same day but not earlier. */
    static void endsNotBeforeStart(Date start, Date end, String what) {
        if (start != null && end != null && end.before(start)) {
            throw badRequest(what + " can't end before it starts");
        }
    }
}
