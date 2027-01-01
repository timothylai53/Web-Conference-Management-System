package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Session;
import com.webcrafters.confease_backend.repository.ScheduleRepository;
import com.webcrafters.confease_backend.repository.SessionRepository;
import com.webcrafters.confease_backend.service.SessionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
@CrossOrigin(origins = "http://localhost:4200")
public class SessionController {

    private final SessionService service;
    private final SessionRepository sessionRepository;
    private final ScheduleRepository scheduleRepository;

    public SessionController(SessionService service, SessionRepository sessionRepository,
                             ScheduleRepository scheduleRepository) {
        this.service = service;
        this.sessionRepository = sessionRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @GetMapping
    public ResponseEntity<List<Session>> getAllSessions() {
        return ResponseEntity.ok(service.getAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Session> getSessionById(@PathVariable Long id) {
        Session session = service.getById(id);
        if (session != null) return ResponseEntity.ok(session);
        return ResponseEntity.notFound().build();
    }

    @PostMapping
    public ResponseEntity<Session> createSession(@RequestBody Session session) {
        checkSlot(session, null);
        return ResponseEntity.status(201).body(service.create(session));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Session> updateSession(@PathVariable Long id, @RequestBody Session session) {
        session.setSession_id(id);
        checkSlot(session, id);
        Session updated = service.update(id, session);
        if (updated != null) return ResponseEntity.ok(updated);
        return ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteSession(@PathVariable Long id) {
        // Schedule entries only place this session, so they go with it
        scheduleRepository.deleteBySessionId(id);
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** The session must end after it starts, and its room must be free for that time (the session itself aside). */
    private void checkSlot(Session session, Long ownId) {
        Checks.endsAfterStart(session.getStart_time(), session.getEnd_time(), "A session");
        if (session.getRoom_id() == null || session.getStart_time() == null || session.getEnd_time() == null) {
            return;
        }
        List<Session> clashes = sessionRepository.findOverlapping(
                session.getRoom_id(), session.getStart_time(), session.getEnd_time(), ownId);
        if (!clashes.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The room is already booked for \"" + clashes.get(0).getTitle() + "\" at that time");
        }
    }
}
