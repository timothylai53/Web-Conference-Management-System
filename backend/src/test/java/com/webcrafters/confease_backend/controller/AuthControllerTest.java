package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Role;
import com.webcrafters.confease_backend.model.User;
import com.webcrafters.confease_backend.model.UserRole;
import com.webcrafters.confease_backend.repository.RoleRepository;
import com.webcrafters.confease_backend.repository.UserRepository;
import com.webcrafters.confease_backend.repository.UserRoleRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.RoleLookup;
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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import({PasswordService.class, TokenService.class, RoleLookup.class})
class AuthControllerTest {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TokenService tokens;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private UserRoleRepository userRoleRepository;

    @MockitoBean
    private RoleRepository roleRepository;

    private User user(String storedPassword) {
        User u = new User();
        u.setUser_id(7L);
        u.setEmail("author@test.com");
        u.setPassword_hash(storedPassword);
        return u;
    }

    @Test
    void registerStoresABcryptHashNotThePlainPassword() throws Exception {
        when(userRepository.findByEmail("new@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleRepository.findAll()).thenReturn(List.of());

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@test.com\",\"password_hash\":\"secret123\",\"first_name\":\"New\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.password_hash").doesNotExist());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        String stored = saved.getValue().getPassword_hash();
        assertThat(stored).isNotEqualTo("secret123");
        assertThat(bcrypt.matches("secret123", stored)).isTrue();
    }

    // With an id in the body, save() would update that row: anyone could take over the admin account
    @Test
    void registerAlwaysCreatesANewAccountEvenWhenTheRequestNamesAnExistingId() throws Exception {
        when(userRepository.findByEmail("attacker@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleRepository.findAll()).thenReturn(List.of());

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"user_id\":6,\"email\":\"attacker@test.com\",\"password_hash\":\"secret123\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getUser_id()).isNull();
    }

    @Test
    void registerRejectsAMissingPassword() throws Exception {
        when(userRepository.findByEmail("new@test.com")).thenReturn(Optional.empty());

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@test.com\",\"first_name\":\"New\"}"))
                .andExpect(status().isBadRequest());

        verify(userRepository, never()).save(any());
    }

    @Test
    void loginAcceptsTheRightPasswordForAHashedAccount() throws Exception {
        when(userRepository.findByEmail("author@test.com"))
                .thenReturn(Optional.of(user(bcrypt.encode("secret123"))));
        when(userRoleRepository.findByUserId(anyLong())).thenReturn(List.of());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.user_id").value(7));
    }

    @Test
    void loginRejectsTheWrongPasswordForAHashedAccount() throws Exception {
        when(userRepository.findByEmail("author@test.com"))
                .thenReturn(Optional.of(user(bcrypt.encode("secret123"))));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithALegacyPlainTextPasswordWorksOnceAndUpgradesItToAHash() throws Exception {
        User legacy = user("password123");
        when(userRepository.findByEmail("author@test.com")).thenReturn(Optional.of(legacy));
        when(userRoleRepository.findByUserId(anyLong())).thenReturn(List.of());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(bcrypt.matches("password123", saved.getValue().getPassword_hash())).isTrue();
    }

    @Test
    void loginForAnAccountWithNoPasswordReturns401NotACrash() throws Exception {
        when(userRepository.findByEmail("author@test.com")).thenReturn(Optional.of(user(null)));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"anything\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginReturnsASignedTokenCarryingTheUsersRole() throws Exception {
        when(userRepository.findByEmail("author@test.com"))
                .thenReturn(Optional.of(user(bcrypt.encode("secret123"))));
        when(userRoleRepository.findByUserId(anyLong())).thenReturn(List.of());

        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = com.jayway.jsonpath.JsonPath.read(body, "$.token");
        assertThat(tokens.verify(token)).contains(new AuthUser(7L, "Author"));
    }

    @Test
    void aNewAccountStartsWithItsEmailUnverifiedWhateverTheRequestSays() throws Exception {
        when(userRepository.findByEmail("new@test.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(roleRepository.findAll()).thenReturn(List.of());

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"new@test.com\",\"password_hash\":\"secret123\",\"is_email_verified\":true}"))
                .andExpect(status().isOk());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getIs_email_verified()).isFalse();
    }

    private void holdsRole(long userId, int roleId, String roleName) {
        when(userRepository.existsById(userId)).thenReturn(true);
        UserRole link = new UserRole();
        link.setUser_id(userId);
        link.setRole_id(roleId);
        when(userRoleRepository.findByUserId(userId)).thenReturn(List.of(link));
        Role role = new Role();
        role.setRole_id(roleId);
        role.setRole_name(roleName);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
    }

    // The page kept the role from login, so a promoted user saw their old pages until they logged in again
    @Test
    void meAnswersWithTheRoleTheUserHoldsNowAndAFreshToken() throws Exception {
        holdsRole(7L, 4, "Chair");
        when(userRepository.findById(7L)).thenReturn(Optional.of(user("hash")));

        String body = mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokens.issue(7L, "Author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("Chair"))
                .andExpect(jsonPath("$.user.email").value("author@test.com"))
                .andExpect(jsonPath("$.user.password_hash").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String token = com.jayway.jsonpath.JsonPath.read(body, "$.token");
        assertThat(tokens.verify(token)).contains(new AuthUser(7L, "Chair"));
    }

    @Test
    void meNeedsALogin() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginGivesTheUsersAssignedRole() throws Exception {
        when(userRepository.findByEmail("author@test.com"))
                .thenReturn(Optional.of(user(bcrypt.encode("secret123"))));
        holdsRole(7L, 2, "Reviewer");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"author@test.com\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("Reviewer"));
    }
}
