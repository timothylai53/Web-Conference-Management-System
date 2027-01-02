package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import({PasswordService.class, TokenService.class})
class UserControllerTest {

    private static final Timestamp CREATED = Timestamp.valueOf("2025-01-01 10:00:00");

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @MockitoBean
    private UserRepository userRepository;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    private User existingUser() {
        User u = new User();
        u.setUser_id(7L);
        u.setEmail("author@test.com");
        u.setPassword_hash(bcrypt.encode("secret123"));
        u.setFirst_name("Old");
        u.setLast_name("Name");
        u.setIs_email_verified(true);
        u.setCreated_at(CREATED);
        return u;
    }

    @Test
    void listingUsersNeverIncludesPasswords() throws Exception {
        when(userRepository.findAll()).thenReturn(List.of(existingUser()));

        mvc.perform(get("/api/users").header("Authorization", as(1, "Admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("author@test.com"))
                .andExpect(jsonPath("$[0].password_hash").doesNotExist());
    }

    @Test
    void gettingOneUserNeverIncludesThePassword() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));

        mvc.perform(get("/api/users/7").header("Authorization", as(7, "Author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.password_hash").doesNotExist());
    }

    // The profile page sends the stored user (which has no password) plus the edited fields.
    @Test
    void profileUpdateWithoutAPasswordKeepsTheExistingPassword() throws Exception {
        User existing = existingUser();
        String originalHash = existing.getPassword_hash();
        when(userRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(7, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"user_id\":7,\"email\":\"author@test.com\",\"first_name\":\"New\","
                                + "\"last_name\":\"Name\",\"affiliation\":\"UUM\",\"role\":\"Author\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.first_name").value("New"))
                .andExpect(jsonPath("$.password_hash").doesNotExist());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPassword_hash()).isEqualTo(originalHash);
        assertThat(saved.getValue().getCreated_at()).isEqualTo(CREATED);
        assertThat(saved.getValue().getIs_email_verified()).isTrue();
        assertThat(saved.getValue().getAffiliation()).isEqualTo("UUM");
    }

    @Test
    void updateWithANewPasswordStoresItsHash() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(7, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password_hash\":\"newSecret456\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(bcrypt.matches("newSecret456", saved.getValue().getPassword_hash())).isTrue();
    }

    @Test
    void creatingAUserStoresAHash() throws Exception {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/users").header("Authorization", as(1, "Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@test.com\",\"password_hash\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.password_hash").doesNotExist());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(bcrypt.matches("secret123", saved.getValue().getPassword_hash())).isTrue();
    }

    @Test
    void listingUsersWithoutLoggingInIsRejected() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        verify(userRepository, never()).findAll();
    }

    @Test
    void listingUsersWithAForgedTokenIsRejected() throws Exception {
        mvc.perform(get("/api/users").header("Authorization", "Bearer abc.def"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listingUsersIsForAdminsOnly() throws Exception {
        mvc.perform(get("/api/users").header("Authorization", as(7, "Author")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", as(2, "Chair")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aUserCannotReadSomeoneElsesProfile() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));

        mvc.perform(get("/api/users/7").header("Authorization", as(8, "Author")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aUserCannotChangeSomeoneElsesProfile() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));

        mvc.perform(put("/api/users/7").header("Authorization", as(8, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password_hash\":\"hijacked\"}"))
                .andExpect(status().isForbidden());
        verify(userRepository, never()).save(any());
    }

    @Test
    void anAdminCanChangeAnyProfile() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(1, "Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"first_name\":\"Fixed\"}"))
                .andExpect(status().isOk());
    }

    // The unique email column refused it with "This conflicts with data that is already saved"
    @Test
    void changingToAnEmailAnotherAccountUsesSaysSo() throws Exception {
        when(userRepository.findById(7L)).thenReturn(Optional.of(existingUser()));
        User other = new User();
        other.setUser_id(8L);
        other.setEmail("taken@test.com");
        when(userRepository.findByEmail("taken@test.com")).thenReturn(Optional.of(other));

        mvc.perform(put("/api/users/7").header("Authorization", as(7, "Author"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"taken@test.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("That email is already used by another account"));
        verify(userRepository, never()).save(any());
    }

    @Test
    void keepingYourOwnEmailIsFine() throws Exception {
        User me = existingUser();
        when(userRepository.findById(7L)).thenReturn(Optional.of(me));
        when(userRepository.findByEmail("author@test.com")).thenReturn(Optional.of(me));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(7, "Author"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"author@test.com\",\"first_name\":\"New\"}"))
                .andExpect(status().isOk());
    }

    // Nothing verifies emails yet, so only an Admin may mark one verified; the profile page can't
    @Test
    void usersCannotMarkTheirOwnEmailVerified() throws Exception {
        User me = existingUser();
        me.setIs_email_verified(false);
        when(userRepository.findById(7L)).thenReturn(Optional.of(me));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(7, "Author"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"is_email_verified\":true,\"first_name\":\"New\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getIs_email_verified()).isFalse();
        assertThat(saved.getValue().getFirst_name()).isEqualTo("New");
    }

    @Test
    void anAdminCanMarkAnEmailVerified() throws Exception {
        User user = existingUser();
        user.setIs_email_verified(false);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/users/7").header("Authorization", as(1, "Admin"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"is_email_verified\":true}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getIs_email_verified()).isTrue();
    }
}
