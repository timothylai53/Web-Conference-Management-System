package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Rebuttal;
import com.webcrafters.confease_backend.repository.RebuttalRepository;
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

@WebMvcTest(RebuttalController.class)
@Import({TokenService.class, Ownership.class})
class RebuttalAccessTest extends PaperAccessFixture {

    @MockitoBean
    RebuttalRepository rebuttalRepository;

    @BeforeEach
    void setUp() {
        Rebuttal rebuttal = new Rebuttal();
        rebuttal.setRebuttal_id(7L);
        rebuttal.setPaper_id(1L);
        rebuttal.setAuthor_id(OWNER);
        rebuttal.setContent("We did run the ablation");
        when(rebuttalRepository.findById(7L)).thenReturn(Optional.of(rebuttal));
        when(rebuttalRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void theAuthorTheChairAndThePapersReviewersCanReadARebuttal() throws Exception {
        mvc.perform(get("/api/rebuttals/7").header("Authorization", author(OWNER))).andExpect(status().isOk());
        mvc.perform(get("/api/rebuttals/7").header("Authorization", reviewer(ASSIGNED_REVIEWER))).andExpect(status().isOk());
        mvc.perform(get("/api/rebuttals/7").header("Authorization", chair())).andExpect(status().isOk());
    }

    @Test
    void otherUsersCantReadIt() throws Exception {
        mvc.perform(get("/api/rebuttals/7").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        mvc.perform(get("/api/rebuttals/7").header("Authorization", reviewer(OTHER_REVIEWER))).andExpect(status().isForbidden());
    }

    @Test
    void listingEveryRebuttalIsForTheChair() throws Exception {
        mvc.perform(get("/api/rebuttals").header("Authorization", author(OWNER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/rebuttals").header("Authorization", chair())).andExpect(status().isOk());
    }

    @Test
    void aRebuttalIsWrittenByTheLoggedInPaperOwner() throws Exception {
        mvc.perform(post("/api/rebuttals").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":1,\"author_id\":20,\"content\":\"Thanks\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Rebuttal> saved = ArgumentCaptor.forClass(Rebuttal.class);
        verify(rebuttalRepository).save(saved.capture());
        assertThat(saved.getValue().getAuthor_id()).isEqualTo(OWNER);
        assertThat(saved.getValue().getSubmitted_at()).isNotNull();
    }

    @Test
    void nobodyRebutsSomeoneElsesPaper() throws Exception {
        mvc.perform(post("/api/rebuttals").header("Authorization", author(OTHER_AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":1,\"content\":\"Thanks\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/rebuttals").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":99,\"content\":\"Thanks\"}"))
                .andExpect(status().isBadRequest());
        verify(rebuttalRepository, never()).save(any());
    }

    @Test
    void onlyItsAuthorEditsARebuttalAndItStaysOnItsPaper() throws Exception {
        mvc.perform(put("/api/rebuttals/7").header("Authorization", author(OTHER_AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"hijack\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/rebuttals/7").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":2,\"author_id\":20,\"content\":\"Updated\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Rebuttal> saved = ArgumentCaptor.forClass(Rebuttal.class);
        verify(rebuttalRepository).save(saved.capture());
        assertThat(saved.getValue().getContent()).isEqualTo("Updated");
        assertThat(saved.getValue().getPaper_id()).isEqualTo(1L);
        assertThat(saved.getValue().getAuthor_id()).isEqualTo(OWNER);
    }

    @Test
    void onlyItsAuthorOrTheChairDeletesIt() throws Exception {
        mvc.perform(delete("/api/rebuttals/7").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        verify(rebuttalRepository, never()).deleteById(any());

        mvc.perform(delete("/api/rebuttals/7").header("Authorization", author(OWNER))).andExpect(status().isNoContent());
        verify(rebuttalRepository).deleteById(7L);
    }
}
