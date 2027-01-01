package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Session;
import com.webcrafters.confease_backend.repository.ScheduleRepository;
import com.webcrafters.confease_backend.repository.SessionRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.SessionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.sql.Timestamp;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A session must end after it starts, and a room holds one session at a time. */
@WebMvcTest(SessionController.class)
@Import({TokenService.class, Ownership.class, SessionServiceImpl.class})
class SessionSchedulingTest extends ApiTestSupport {

    @MockitoBean
    ScheduleRepository scheduleRepository;
    @MockitoBean
    SessionRepository sessionRepository;

    private static String body(String start, String end) {
        return "{\"title\":\"Keynote\",\"room_id\":4,\"start_time\":\"" + start + "\",\"end_time\":\"" + end + "\"}";
    }

    @BeforeEach
    void setUp() {
        when(sessionRepository.existsById(1L)).thenReturn(true);
        when(sessionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(sessionRepository.findOverlapping(anyLong(), any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void aSessionThatEndsBeforeItStartsIsRefused() throws Exception {
        mvc.perform(post("/api/sessions").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2027-03-01T10:00:00Z", "2027-03-01T09:00:00Z")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/sessions").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2027-03-01T10:00:00Z", "2027-03-01T10:00:00Z")))
                .andExpect(status().isBadRequest());
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void aRoomCantHoldTwoSessionsAtOnce() throws Exception {
        Session taken = new Session();
        taken.setSession_id(7L);
        taken.setTitle("Panel");
        when(sessionRepository.findOverlapping(eq(4L), any(Timestamp.class), any(Timestamp.class), isNull())).thenReturn(List.of(taken));

        mvc.perform(post("/api/sessions").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2027-03-01T09:30:00Z", "2027-03-01T10:30:00Z")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The room is already booked for \"Panel\" at that time"));
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void aFreeSlotIsBooked() throws Exception {
        mvc.perform(post("/api/sessions").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2027-03-01T09:00:00Z", "2027-03-01T10:00:00Z")))
                .andExpect(status().isCreated());
        verify(sessionRepository).save(any());
    }

    @Test
    void movingASessionDoesntClashWithItself() throws Exception {
        mvc.perform(put("/api/sessions/1").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content(body("2027-03-01T09:00:00Z", "2027-03-01T11:00:00Z")))
                .andExpect(status().isOk());
        verify(sessionRepository).findOverlapping(eq(4L), any(Timestamp.class), any(Timestamp.class), eq(1L));
    }
}
