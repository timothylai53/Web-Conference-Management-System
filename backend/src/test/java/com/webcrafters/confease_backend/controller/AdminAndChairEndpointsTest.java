package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Room;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.UserRoleServiceImpl;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Logs, notifications and role assignments are for Admins; rooms and score criteria are set up by the Chair. */
@WebMvcTest({EmailLogController.class, LogActivityController.class, NotificationController.class,
        UserRoleController.class, RoomController.class, ScoreCriterionController.class})
@Import({TokenService.class, Ownership.class, UserRoleServiceImpl.class})
class AdminAndChairEndpointsTest extends ApiTestSupport {

    @MockitoBean
    EmailLogRepository emailLogRepository;
    @MockitoBean
    LogActivityRepository logActivityRepository;
    @MockitoBean
    NotificationRepository notificationRepository;
    @MockitoBean
    UserRoleRepository userRoleRepository;
    @MockitoBean
    RoomRepository roomRepository;
    @MockitoBean
    ScoreCriterionRepository scoreCriterionRepository;
    @MockitoBean
    SessionRepository sessionRepository;
    @MockitoBean
    ScheduleRepository scheduleRepository;

    @BeforeEach
    void setUp() {
        Room room = new Room();
        room.setRoom_id(4L);
        room.setName("Hall A");
        room.setCapacity(100);
        when(roomRepository.findById(4L)).thenReturn(Optional.of(room));
        when(roomRepository.findById(5L)).thenReturn(Optional.empty());
        when(roomRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(scoreCriterionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void logsNotificationsAndRoleAssignmentsAreAdminOnly() throws Exception {
        for (String path : new String[]{"/api/email-logs", "/api/log-activities", "/api/notifications", "/api/user-roles"}) {
            mvc.perform(get(path).header("Authorization", chair())).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", author())).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", admin())).andExpect(status().isOk());
        }
        mvc.perform(post("/api/user-roles").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"user_id\":8,\"role_id\":1}")).andExpect(status().isForbidden());
        verify(userRoleRepository, never()).save(any());
    }

    @Test
    void theChairSetsUpRoomsAndScoreCriteria() throws Exception {
        mvc.perform(post("/api/rooms").header("Authorization", author()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hall B\",\"capacity\":50}")).andExpect(status().isForbidden());
        mvc.perform(post("/api/score-criteria").header("Authorization", author()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Novelty\"}")).andExpect(status().isForbidden());
        verify(roomRepository, never()).save(any());

        mvc.perform(post("/api/rooms").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hall B\",\"capacity\":50}")).andExpect(status().isCreated());
        mvc.perform(post("/api/score-criteria").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Novelty\"}")).andExpect(status().isCreated());
        // Anyone, even without logging in, can see the rooms of the programme
        mvc.perform(get("/api/rooms")).andExpect(status().isOk());
    }

    @Test
    void editingARoomChangesThatRoom() throws Exception {
        mvc.perform(put("/api/rooms/4").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hall A (main)\",\"capacity\":120}")).andExpect(status().isOk());
        ArgumentCaptor<Room> saved = ArgumentCaptor.forClass(Room.class);
        verify(roomRepository).save(saved.capture());
        assertThat(saved.getValue().getRoom_id()).isEqualTo(4L);
        assertThat(saved.getValue().getCapacity()).isEqualTo(120);

        mvc.perform(put("/api/rooms/5").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ghost\"}")).andExpect(status().isNotFound());
    }

    @Test
    void aRoomNeedsANameAndARealCapacity() throws Exception {
        mvc.perform(post("/api/rooms").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hall C\",\"capacity\":-5}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/rooms").header("Authorization", chair()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"  \",\"capacity\":10}")).andExpect(status().isBadRequest());
        verify(roomRepository, never()).save(any());
    }

    @Test
    void aRoomStillInTheProgrammeCannotBeDeleted() throws Exception {
        when(roomRepository.existsById(4L)).thenReturn(true);
        when(sessionRepository.countByRoom(4L)).thenReturn(2L);

        mvc.perform(delete("/api/rooms/4").header("Authorization", chair()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Hall A is still used by 2 sessions; move them to another room first"));
        verify(roomRepository, never()).deleteById(any());

        when(sessionRepository.countByRoom(4L)).thenReturn(0L);
        when(scheduleRepository.countByRoom(4L)).thenReturn(1L);
        mvc.perform(delete("/api/rooms/4").header("Authorization", chair()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Hall A is still used by 1 schedule entry; move it to another room first"));

        when(scheduleRepository.countByRoom(4L)).thenReturn(0L);
        mvc.perform(delete("/api/rooms/4").header("Authorization", chair())).andExpect(status().isNoContent());
        verify(roomRepository).deleteById(4L);
    }
}
