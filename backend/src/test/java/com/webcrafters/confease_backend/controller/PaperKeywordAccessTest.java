package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.PaperKeyword;
import com.webcrafters.confease_backend.model.PaperKeywordId;
import com.webcrafters.confease_backend.repository.PaperKeywordRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaperKeywordController.class)
@Import({TokenService.class, Ownership.class})
class PaperKeywordAccessTest extends PaperAccessFixture {

    @MockitoBean
    PaperKeywordRepository paperKeywordRepository;

    private static PaperKeywordId id(long paperId, int keywordId) {
        PaperKeywordId id = new PaperKeywordId();
        id.setPaper_id(paperId);
        id.setKeyword_id(keywordId);
        return id;
    }

    @BeforeEach
    void setUp() {
        PaperKeyword link = new PaperKeyword();
        link.setPaper_id(1L);
        link.setKeyword_id(5);
        when(paperKeywordRepository.findById(id(1L, 5))).thenReturn(Optional.of(link));
        when(paperKeywordRepository.existsById(id(1L, 5))).thenReturn(true);
        when(paperKeywordRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void aPapersKeywordIsFoundByItsPaperAndKeyword() throws Exception {
        mvc.perform(get("/api/paper-keywords/1/5").header("Authorization", author(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyword_id").value(5));
        mvc.perform(get("/api/paper-keywords/1/5").header("Authorization", reviewer(ASSIGNED_REVIEWER))).andExpect(status().isOk());
    }

    @Test
    void otherUsersCantSeeIt() throws Exception {
        mvc.perform(get("/api/paper-keywords/1/5").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        mvc.perform(get("/api/paper-keywords").header("Authorization", author(OWNER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/paper-keywords").header("Authorization", chair())).andExpect(status().isOk());
    }

    @Test
    void onlyThePaperOwnerTagsTheirPaper() throws Exception {
        mvc.perform(post("/api/paper-keywords").header("Authorization", author(OTHER_AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1,\"keyword_id\":6}"))
                .andExpect(status().isForbidden());
        verify(paperKeywordRepository, never()).save(any());

        mvc.perform(post("/api/paper-keywords").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1,\"keyword_id\":6}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/paper-keywords").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":99,\"keyword_id\":6}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyThePaperOwnerRemovesATag() throws Exception {
        mvc.perform(delete("/api/paper-keywords/1/5").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        verify(paperKeywordRepository, never()).deleteById(any());

        mvc.perform(delete("/api/paper-keywords/1/5").header("Authorization", author(OWNER))).andExpect(status().isNoContent());
        verify(paperKeywordRepository).deleteById(id(1L, 5));
    }
}
