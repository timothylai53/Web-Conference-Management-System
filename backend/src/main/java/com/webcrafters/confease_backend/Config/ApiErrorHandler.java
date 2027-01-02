package com.webcrafters.confease_backend.config;

import com.webcrafters.confease_backend.security.ForbiddenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sends the reason of a ResponseStatusException or ForbiddenException as {"message": "..."} so the
 * pages can show it. Only these deliberate errors are covered; other exceptions keep Spring's
 * default body, which doesn't expose internal messages.
 */
@RestControllerAdvice
public class ApiErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    // MySQL names the referencing table and the referenced one, e.g.
    // "... constraint fails (`cmsdb`.`paper`, CONSTRAINT `paper_ibfk_1` FOREIGN KEY (`track_id`) REFERENCES `track` (`track_id`))"
    private static final Pattern FOREIGN_KEY =
            Pattern.compile("constraint fails \\(`[^`]+`\\.`([^`]+)`.*REFERENCES `([^`]+)`");

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handle(ResponseStatusException e) {
        String message = e.getReason() != null ? e.getReason() : e.getStatusCode().toString();
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", message));
    }

    /** Someone else's data: the fixed reason, the same one the access rules give for a wrong role. */
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, String>> handle(ForbiddenException e) {
        return answer(HttpStatus.FORBIDDEN, e.getMessage());
    }

    /**
     * The database refused a change, usually because of a foreign key: deleting a row that others
     * still point at, or saving one that points at a row that doesn't exist. The answer says which
     * kind of record is involved, never the SQL.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handle(DataIntegrityViolationException e) {
        String cause = String.valueOf(NestedExceptionUtils.getMostSpecificCause(e).getMessage());
        log.warn("Refused by the database: {}", cause);
        Matcher names = FOREIGN_KEY.matcher(cause);
        if (names.find()) {
            String child = label(names.group(1));
            String parent = label(names.group(2));
            if (cause.contains("Cannot delete or update a parent row")) {
                return answer(HttpStatus.CONFLICT, "This " + parent + " is still used by " + child + "s; move or delete those first");
            }
            if (cause.contains("Cannot add or update a child row")) {
                return answer(HttpStatus.BAD_REQUEST, "The " + parent + " it refers to doesn't exist");
            }
        }
        return answer(HttpStatus.CONFLICT, "This conflicts with data that is already saved");
    }

    private static String label(String table) {
        return table.replace('_', ' ');
    }

    private static ResponseEntity<Map<String, String>> answer(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
