package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.repository.ConferenceRepository;
import com.webcrafters.confease_backend.repository.EventRepository;
import com.webcrafters.confease_backend.repository.ScheduleRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ConferenceController.class, EventController.class, ScheduleController.class})
@Import({TokenService.class, Ownership.class})
class ConferenceEventScheduleTest extends ApiTestSupport {

    @MockitoBean
    ConferenceRepository conferenceRepository;
    @MockitoBean
    EventRepository eventRepository;
    @MockitoBean
    ScheduleRepository scheduleRepository;

    @BeforeEach
    void setUp() {
        Conference existing = new Conference();
        existing.setConference_id(1L);
        existing.setTitle("ICSC");
        existing.setCreated_by(CHAIR_USER);
        when(conferenceRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(conferenceRepository.findById(2L)).thenReturn(Optional.empty());
        when(conferenceRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(scheduleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void aNewConferenceIsCreatedByTheLoggedInChair() throws Exception {
        mvc.perform(post("/api/conferences").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"ICSC\",\"start_date\":\"2027-08-10\",\"end_date\":\"2027-08-12\",\"created_by\":99}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Conference> saved = ArgumentCaptor.forClass(Conference.class);
        verify(conferenceRepository).save(saved.capture());
        assertThat(saved.getValue().getCreated_by()).isEqualTo(CHAIR_USER);
    }

    @Test
    void editingAConferenceKeepsWhoCreatedIt() throws Exception {
        mvc.perform(put("/api/conferences/1").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"ICSC 2027\",\"created_by\":99}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Conference> saved = ArgumentCaptor.forClass(Conference.class);
        verify(conferenceRepository).save(saved.capture());
        assertThat(saved.getValue().getTitle()).isEqualTo("ICSC 2027");
        assertThat(saved.getValue().getCreated_by()).isEqualTo(CHAIR_USER);
    }

    @Test
    void aConferenceCantEndBeforeItStarts() throws Exception {
        String backwards = "{\"title\":\"ICSC\",\"start_date\":\"2027-08-12\",\"end_date\":\"2027-08-10\"}";
        mvc.perform(post("/api/conferences").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content(backwards)).andExpect(status().isBadRequest());
        mvc.perform(put("/api/conferences/1").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content(backwards)).andExpect(status().isBadRequest());
        verify(conferenceRepository, never()).save(any());
    }

    @Test
    void onlyTheChairManagesConferences() throws Exception {
        mvc.perform(post("/api/conferences").header("Authorization", author()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Mine\"}")).andExpect(status().isForbidden());
        mvc.perform(delete("/api/conferences/1").header("Authorization", author())).andExpect(status().isForbidden());
        // Conference details are public
        mvc.perform(get("/api/conferences/1")).andExpect(status().isOk());
        mvc.perform(get("/api/conferences/2")).andExpect(status().isNotFound());
    }

    @Test
    void eventsAndScheduleSlotsMustEndAfterTheyStart() throws Exception {
        mvc.perform(post("/api/events").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Day 1\",\"start_time\":\"2027-08-10T17:00:00Z\",\"end_time\":\"2027-08-10T09:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/schedules").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"session_id\":1,\"start_time\":\"2027-08-10T11:00:00Z\",\"end_time\":\"2027-08-10T10:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        verify(eventRepository, never()).save(any());
        verify(scheduleRepository, never()).save(any());

        mvc.perform(post("/api/events").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Day 1\",\"start_time\":\"2027-08-10T09:00:00Z\",\"end_time\":\"2027-08-10T17:00:00Z\"}"))
                .andExpect(status().isCreated());
    }
}
