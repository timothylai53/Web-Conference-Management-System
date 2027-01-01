package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Room;
import com.webcrafters.confease_backend.repository.RoomRepository;
import com.webcrafters.confease_backend.repository.ScheduleRepository;
import com.webcrafters.confease_backend.repository.SessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/rooms")
@CrossOrigin(origins = "http://localhost:4200")
public class RoomController {

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private ScheduleRepository scheduleRepository;

    // Get all rooms
    @GetMapping
    public ResponseEntity<List<Room>> getAllRooms() {
        List<Room> rooms = roomRepository.findAll();
        return ResponseEntity.ok(rooms);
    }

    // Get room by ID
    @GetMapping("/{id}")
    public ResponseEntity<Room> getRoomById(@PathVariable Long id) {
        Optional<Room> room = roomRepository.findById(id);
        if (room.isPresent()) {
            return ResponseEntity.ok(room.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Create a new room
    @PostMapping
    public ResponseEntity<Room> createRoom(@RequestBody Room room) {
        checkRoom(room);
        Room savedRoom = roomRepository.save(room);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedRoom);
    }

    // Update an existing room
    @PutMapping("/{id}")
    public ResponseEntity<Room> updateRoom(@PathVariable Long id, @RequestBody Room roomDetails) {
        Optional<Room> optionalRoom = roomRepository.findById(id);
        if (optionalRoom.isPresent()) {
            Room room = optionalRoom.get();
            // Update fields
            room.setName(roomDetails.getName());
            room.setCapacity(roomDetails.getCapacity());
            room.setLocation(roomDetails.getLocation());

            checkRoom(room);
            Room updatedRoom = roomRepository.save(room);
            return ResponseEntity.ok(updatedRoom);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Delete a room
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        if (roomRepository.existsById(id)) {
            checkNotInUse(id);
            roomRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    // Sessions and schedule entries point at their room, so deleting it would break them
    private void checkNotInUse(Long id) {
        long sessions = sessionRepository.countByRoom(id);
        long entries = scheduleRepository.countByRoom(id);
        if (sessions == 0 && entries == 0) {
            return;
        }
        String name = roomRepository.findById(id).map(Room::getName).orElse("This room");
        String usedBy = sessions > 0
                ? sessions + (sessions == 1 ? " session; move it" : " sessions; move them")
                : entries + (entries == 1 ? " schedule entry; move it" : " schedule entries; move them");
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                name + " is still used by " + usedBy + " to another room first");
    }

    private static void checkRoom(Room room) {
        if (room.getName() == null || room.getName().isBlank()) {
            throw Checks.badRequest("A room needs a name");
        }
        if (room.getCapacity() != null && room.getCapacity() < 1) {
            throw Checks.badRequest("A room's capacity must be at least 1");
        }
    }
}
