package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.model.Role;
import com.webcrafters.confease_backend.model.Session;
import com.webcrafters.confease_backend.model.Track;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.ReviewerServiceImpl;
import com.webcrafters.confease_backend.service.RoleServiceImpl;
import com.webcrafters.confease_backend.service.SessionServiceImpl;
import com.webcrafters.confease_backend.service.TrackServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tracks, sessions, roles and reviewers go through the shared CrudServiceImpl. A missing id is a 404,
 * and an update always changes the row named in the URL, whatever id the body carries.
 */
@WebMvcTest({TrackController.class, SessionController.class, RoleController.class, ReviewerController.class})
@Import({TokenService.class, Ownership.class,
        TrackServiceImpl.class, SessionServiceImpl.class, RoleServiceImpl.class, ReviewerServiceImpl.class})
class CrudServiceControllersTest extends ApiTestSupport {

    @MockitoBean
    TrackRepository trackRepository;
    @MockitoBean
    SessionRepository sessionRepository;
    @MockitoBean
    RoleRepository roleRepository;
    @MockitoBean
    PaperRepository paperRepository;
    @MockitoBean
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        when(trackRepository.existsById(1L)).thenReturn(true);
        when(sessionRepository.existsById(1L)).thenReturn(true);
        when(roleRepository.existsById(1)).thenReturn(true);
        when(reviewerRepository.existsById(1L)).thenReturn(true);
        when(trackRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(sessionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(roleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reviewerRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(sessionRepository.findOverlapping(anyLong(), any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void aMissingTrackOrSessionIs404() throws Exception {
        mvc.perform(get("/api/tracks/2").header("Authorization", chair())).andExpect(status().isNotFound());
        mvc.perform(put("/api/tracks/2").header("Authorization", chair())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"AI\"}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/tracks/2").header("Authorization", chair())).andExpect(status().isNotFound());
        mvc.perform(get("/api/sessions/2").header("Authorization", chair())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/sessions/2").header("Authorization", chair())).andExpect(status().isNotFound());
        mvc.perform(get("/api/reviewers/2").header("Authorization", chair())).andExpect(status().isNotFound());
        verify(trackRepository, never()).save(any());
    }

    @Test
    void updatingATrackChangesTheTrackInTheUrl() throws Exception {
        // No id in the body used to insert a copy; another id overwrote that other track
        mvc.perform(put("/api/tracks/1").header("Authorization", chair())
                .contentType(MediaType.APPLICATION_JSON).content("{\"track_id\":2,\"name\":\"AI\"}")).andExpect(status().isOk());
        mvc.perform(put("/api/tracks/1").header("Authorization", chair())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"AI\"}")).andExpect(status().isOk());

        ArgumentCaptor<Track> saved = ArgumentCaptor.forClass(Track.class);
        verify(trackRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Track::getTrack_id).containsOnly(1L);
    }

    @Test
    void updatingASessionRoleOrReviewerChangesTheOneInTheUrl() throws Exception {
        mvc.perform(put("/api/sessions/1").header("Authorization", chair())
                .contentType(MediaType.APPLICATION_JSON).content("{\"session_id\":2,\"title\":\"Keynote\"}")).andExpect(status().isOk());
        mvc.perform(put("/api/roles/1").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role_id\":2,\"role_name\":\"Chair\"}")).andExpect(status().isOk());
        mvc.perform(put("/api/reviewers/1").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reviewer_id\":2,\"user_id\":9}")).andExpect(status().isOk());

        ArgumentCaptor<Session> session = ArgumentCaptor.forClass(Session.class);
        verify(sessionRepository).save(session.capture());
        assertThat(session.getValue().getSession_id()).isEqualTo(1L);
        ArgumentCaptor<Role> role = ArgumentCaptor.forClass(Role.class);
        verify(roleRepository).save(role.capture());
        assertThat(role.getValue().getRole_id()).isEqualTo(1);
        ArgumentCaptor<Reviewer> reviewer = ArgumentCaptor.forClass(Reviewer.class);
        verify(reviewerRepository).save(reviewer.capture());
        assertThat(reviewer.getValue().getReviewer_id()).isEqualTo(1L);
    }

    @Test
    void aMissingRoleIs404() throws Exception {
        mvc.perform(get("/api/roles/2").header("Authorization", admin())).andExpect(status().isNotFound());
        mvc.perform(put("/api/roles/2").header("Authorization", admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"role_name\":\"X\"}")).andExpect(status().isNotFound());
    }
}
