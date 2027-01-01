package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Keyword;
import com.webcrafters.confease_backend.repository.KeywordRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Keywords are unique, so adding one that already exists hands back the existing keyword. */
@WebMvcTest(KeywordController.class)
@Import({TokenService.class, Ownership.class})
class KeywordControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private KeywordRepository keywordRepository;
    @MockitoBean
    private com.webcrafters.confease_backend.repository.RegistrationRepository registrationRepository;
    @MockitoBean
    private com.webcrafters.confease_backend.repository.ReviewerRepository reviewerRepository;
    @MockitoBean
    private com.webcrafters.confease_backend.repository.ReviewAssignmentRepository reviewAssignmentRepository;

    private String author() {
        return "Bearer " + tokens.issue(8L, "Author");
    }

    private static Keyword keyword(int id, String text) {
        Keyword k = new Keyword();
        k.setKeyword_id(id);
        k.setKeyword(text);
        return k;
    }

    @Test
    void anExistingKeywordIsReusedWhateverItsCase() throws Exception {
        when(keywordRepository.findByKeywordIgnoreCase("machine learning")).thenReturn(Optional.of(keyword(5, "Machine Learning")));

        mvc.perform(post("/api/keywords").header("Authorization", author())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"keyword\":\"  machine learning \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyword_id").value(5));
        verify(keywordRepository, never()).save(any());
    }

    @Test
    void aNewKeywordIsStoredTrimmed() throws Exception {
        when(keywordRepository.findByKeywordIgnoreCase("Robotics")).thenReturn(Optional.empty());
        when(keywordRepository.save(any())).thenAnswer(i -> {
            Keyword k = i.getArgument(0);
            k.setKeyword_id(9);
            return k;
        });

        mvc.perform(post("/api/keywords").header("Authorization", author())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"keyword\":\" Robotics \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.keyword").value("Robotics"))
                .andExpect(jsonPath("$.keyword_id").value(9));
    }

    @Test
    void aBlankKeywordIsRefused() throws Exception {
        mvc.perform(post("/api/keywords").header("Authorization", author())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"keyword\":\"   \"}"))
                .andExpect(status().isBadRequest());
        verify(keywordRepository, never()).save(any());
    }
}
