package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Payment;
import com.webcrafters.confease_backend.model.Registration;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.UploadedFiles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FileController.class)
@Import({TokenService.class, Ownership.class, UploadedFiles.class})
class FileControllerTest {

    private static final Path UPLOADS;

    static {
        try {
            UPLOADS = Files.createTempDirectory("uploads-test");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("app.upload-dir", UPLOADS::toString);
    }

    private static final byte[] PDF = "%PDF-1.4\nhello".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0};

    private static final long OWNER = 5L;
    private static final long OTHER = 4L;
    private static final long REVIEWER_USER = 3L;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private PaymentRepository paymentRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    @BeforeEach
    void storedFiles() throws IOException {
        Files.write(UPLOADS.resolve("paper.pdf"), PDF);
        Files.write(UPLOADS.resolve("receipt.pdf"), PDF);
        Files.write(UPLOADS.resolve("orphan.pdf"), PDF);

        Paper paper = new Paper();
        paper.setPaper_id(1L);
        paper.setSubmitted_by(OWNER);
        paper.setSubmission_file("paper.pdf");
        when(paperRepository.findBySubmissionFile("paper.pdf")).thenReturn(List.of(paper));

        Payment payment = new Payment();
        payment.setRegistration_id(20L);
        payment.setReceipt_file("receipt.pdf");
        when(paymentRepository.findByReceiptFile("receipt.pdf")).thenReturn(List.of(payment));
        Registration registration = new Registration();
        registration.setRegistration_id(20L);
        registration.setUser_id(OWNER);
        when(registrationRepository.findById(20L)).thenReturn(Optional.of(registration));

        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(REVIEWER_USER);
        when(reviewerRepository.findByUserId(REVIEWER_USER)).thenReturn(Optional.of(reviewer));
        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setReviewer_id(30L);
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(assignment));
    }

    @Test
    void downloadsNeedALogin() throws Exception {
        mvc.perform(get("/api/files/paper.pdf")).andExpect(status().isUnauthorized());
    }

    @Test
    void aPaperFileIsForItsOwnerTheChairAndAssignedReviewers() throws Exception {
        mvc.perform(get("/api/files/paper.pdf").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/files/paper.pdf").header("Authorization", as(REVIEWER_USER, "Reviewer")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/files/paper.pdf").header("Authorization", as(2L, "Chair")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/files/paper.pdf").header("Authorization", as(OTHER, "Author")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aReceiptIsForTheRegistrationOwnerAndTheChair() throws Exception {
        mvc.perform(get("/api/files/receipt.pdf").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/files/receipt.pdf").header("Authorization", as(2L, "Chair")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/files/receipt.pdf").header("Authorization", as(OTHER, "Author")))
                .andExpect(status().isForbidden());
    }

    @Test
    void aFileNothingPointsToIsAdminOnly() throws Exception {
        mvc.perform(get("/api/files/orphan.pdf").header("Authorization", as(OTHER, "Author")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/files/orphan.pdf").header("Authorization", as(1L, "Admin")))
                .andExpect(status().isOk());
    }

    @Test
    void onlyTheOwnerCanDeleteAPaperFile() throws Exception {
        mvc.perform(delete("/api/files/paper.pdf").header("Authorization", as(OTHER, "Author")))
                .andExpect(status().isForbidden());
        assertThat(UPLOADS.resolve("paper.pdf")).exists();

        mvc.perform(delete("/api/files/paper.pdf").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk());
        assertThat(UPLOADS.resolve("paper.pdf")).doesNotExist();
    }

    private String upload(long userId) throws Exception {
        MockMultipartFile pdf = new MockMultipartFile("file", "robots.pdf", "application/pdf", PDF);
        String body = mvc.perform(multipart("/api/files/upload").file(pdf).header("Authorization", as(userId, "Author")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.filename");
    }

    // The page uploads the file first; when the paper is then refused, nothing names the file
    @Test
    void anUploaderCanTakeBackTheirLatestUpload() throws Exception {
        String stored = upload(OWNER);

        mvc.perform(delete("/api/files/upload/" + stored).header("Authorization", as(OTHER, "Author")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/files/upload/orphan.pdf").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isForbidden());
        assertThat(UPLOADS.resolve(stored)).exists();
        assertThat(UPLOADS.resolve("orphan.pdf")).exists();

        mvc.perform(delete("/api/files/upload/" + stored).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isNoContent());
        assertThat(UPLOADS.resolve(stored)).doesNotExist();
    }

    // The paper can be saved although its response never reached the page
    @Test
    void takingBackAnUploadKeepsAFileAPaperNames() throws Exception {
        String stored = upload(OWNER);
        Paper saved = new Paper();
        saved.setSubmitted_by(OWNER);
        saved.setSubmission_file(stored);
        when(paperRepository.findBySubmissionFile(stored)).thenReturn(List.of(saved));

        mvc.perform(delete("/api/files/upload/" + stored).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isNoContent());
        assertThat(UPLOADS.resolve(stored)).exists();
    }

    @Test
    void uploadRejectsFilesThatAreNotPdfOrImages() throws Exception {
        MockMultipartFile fake = new MockMultipartFile("file", "paper.pdf", "application/pdf",
                "<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII));

        mvc.perform(multipart("/api/files/upload").file(fake).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadNamesTheFileByWhatItContains() throws Exception {
        MockMultipartFile pdf = new MockMultipartFile("file", "My Paper.PDF", "application/pdf", PDF);
        mvc.perform(multipart("/api/files/upload").file(pdf).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filename").value(org.hamcrest.Matchers.endsWith(".pdf")));

        // Used to throw (500) when the name had no extension
        MockMultipartFile png = new MockMultipartFile("file", "receipt", "image/png", PNG);
        mvc.perform(multipart("/api/files/upload").file(png).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filename").value(org.hamcrest.Matchers.endsWith(".png")));
    }
}
