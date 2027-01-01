package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Author;
import com.webcrafters.confease_backend.repository.AuthorRepository;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The author list of a paper belongs to whoever submitted the paper. */
@WebMvcTest(AuthorController.class)
@Import({TokenService.class, Ownership.class})
class AuthorAccessTest extends PaperAccessFixture {

    @MockitoBean
    AuthorRepository authorRepository;

    @BeforeEach
    void setUp() {
        Author author = new Author();
        author.setAuthor_id(11L);
        author.setPaper_id(1L);
        author.setAuthor_order(1);
        when(authorRepository.findById(11L)).thenReturn(Optional.of(author));
        when(authorRepository.findByPaperId(1L)).thenReturn(List.of(author));
        when(authorRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void thePaperOwnerAndTheChairSeeItsAuthors() throws Exception {
        mvc.perform(get("/api/author/paper/1").header("Authorization", author(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author_id").value(11));
        mvc.perform(get("/api/author/paper/1").header("Authorization", chair())).andExpect(status().isOk());
        mvc.perform(get("/api/author/11").header("Authorization", author(OWNER))).andExpect(status().isOk());
    }

    @Test
    void otherUsersDontSeeThem() throws Exception {
        mvc.perform(get("/api/author/paper/1").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        mvc.perform(get("/api/author/11").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        mvc.perform(get("/api/author").header("Authorization", author(OWNER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/author").header("Authorization", chair())).andExpect(status().isOk());
    }

    @Test
    void unknownPapersAndAuthorsAre404() throws Exception {
        mvc.perform(get("/api/author/paper/99").header("Authorization", author(OWNER))).andExpect(status().isNotFound());
        mvc.perform(get("/api/author/12").header("Authorization", author(OWNER))).andExpect(status().isNotFound());
    }

    @Test
    void authorsAreAddedOnlyToYourOwnPaper() throws Exception {
        mvc.perform(post("/api/author").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"author_id\":11,\"paper_id\":1,\"author_order\":2}"))
                .andExpect(status().isCreated());
        ArgumentCaptor<Author> saved = ArgumentCaptor.forClass(Author.class);
        verify(authorRepository).save(saved.capture());
        // A new row, never an overwrite of an existing author
        assertThat(saved.getValue().getAuthor_id()).isNull();

        mvc.perform(post("/api/author").header("Authorization", author(OTHER_AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/author").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":99}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void keepsTheCoAuthorDetailsThePaperFormSends() throws Exception {
        mvc.perform(post("/api/author").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paper_id\":1,\"first_name\":\"Ada\",\"last_name\":\"Lovelace\",\"email\":\"ada@uni.edu\","
                                + "\"affiliation\":\"UUM\",\"is_corresponding_author\":true,\"author_order\":2}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.first_name").value("Ada"))
                .andExpect(jsonPath("$.is_corresponding_author").value(true));

        ArgumentCaptor<Author> saved = ArgumentCaptor.forClass(Author.class);
        verify(authorRepository).save(saved.capture());
        assertThat(saved.getValue().getLast_name()).isEqualTo("Lovelace");
        assertThat(saved.getValue().getEmail()).isEqualTo("ada@uni.edu");
        assertThat(saved.getValue().getAffiliation()).isEqualTo("UUM");
        assertThat(saved.getValue().getIs_corresponding()).isTrue();
    }

    @Test
    void updatingChangesTheExistingAuthorAndKeepsItOnItsPaper() throws Exception {
        mvc.perform(put("/api/author/11").header("Authorization", author(OTHER_AUTHOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"author_order\":3}"))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/author/11").header("Authorization", author(OWNER))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paper_id\":2,\"author_order\":3}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Author> saved = ArgumentCaptor.forClass(Author.class);
        verify(authorRepository).save(saved.capture());
        assertThat(saved.getValue().getAuthor_id()).isEqualTo(11L);
        assertThat(saved.getValue().getPaper_id()).isEqualTo(1L);
        assertThat(saved.getValue().getAuthor_order()).isEqualTo(3);
    }

    @Test
    void onlyThePaperOwnerRemovesAnAuthor() throws Exception {
        mvc.perform(delete("/api/author/11").header("Authorization", author(OTHER_AUTHOR))).andExpect(status().isForbidden());
        verify(authorRepository, never()).deleteById(any());

        mvc.perform(delete("/api/author/11").header("Authorization", author(OWNER))).andExpect(status().isNoContent());
        verify(authorRepository).deleteById(11L);
    }
}
