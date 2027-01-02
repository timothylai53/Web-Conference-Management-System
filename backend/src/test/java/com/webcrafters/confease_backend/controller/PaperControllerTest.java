package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Conference;
import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.ReviewAssignment;
import com.webcrafters.confease_backend.model.Reviewer;
import com.webcrafters.confease_backend.model.Track;
import com.webcrafters.confease_backend.repository.*;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.security.TokenService;
import com.webcrafters.confease_backend.service.ConferenceDeadlines;
import com.webcrafters.confease_backend.service.UploadedFiles;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaperController.class)
@Import({TokenService.class, Ownership.class, ConferenceDeadlines.class})
class PaperControllerTest {

    private static final long OWNER = 5L;
    private static final long OTHER_AUTHOR = 4L;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokens;

    @MockitoBean
    private PaperRepository paperRepository;
    @MockitoBean
    private RegistrationRepository registrationRepository;
    @MockitoBean
    private ReviewerRepository reviewerRepository;
    @MockitoBean
    private ReviewAssignmentRepository reviewAssignmentRepository;
    @MockitoBean
    private AuthorRepository authorRepository;
    @MockitoBean
    private PaperKeywordRepository paperKeywordRepository;
    @MockitoBean
    private TrackRepository trackRepository;
    @MockitoBean
    private ConferenceRepository conferenceRepository;
    @MockitoBean
    private UploadedFiles uploadedFiles;

    private String as(long userId, String role) {
        return "Bearer " + tokens.issue(userId, role);
    }

    private Paper paperOwnedBy(long userId) {
        Paper p = new Paper();
        p.setPaper_id(1L);
        p.setTitle("Paper");
        p.setStatus("Rejected");
        p.setSubmitted_by(userId);
        return p;
    }

    /** Track 3 belongs to conference 1, whose dates are set by the caller. */
    private Conference track3InConference1() {
        Track track = new Track();
        track.setTrack_id(3L);
        track.setConference_id(1L);
        when(trackRepository.findById(3L)).thenReturn(Optional.of(track));
        Conference conference = new Conference();
        conference.setConference_id(1L);
        when(conferenceRepository.findById(1L)).thenReturn(Optional.of(conference));
        return conference;
    }

    private static Date daysFromToday(int days) {
        return Date.valueOf(LocalDate.now().plusDays(days));
    }

    private org.springframework.test.web.servlet.ResultActions submit(String body) throws Exception {
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));
        return mvc.perform(post("/api/papers").header("Authorization", as(OWNER, "Author"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void aNewPaperIsAlwaysSubmittedByTheLoggedInUser() throws Exception {
        track3InConference1();
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/papers").header("Authorization", as(OTHER_AUTHOR, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Mine\",\"track_id\":3,\"submission_file\":\"mine.pdf\",\"submitted_by\":99,\"status\":\"Accepted\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Paper> saved = ArgumentCaptor.forClass(Paper.class);
        verify(paperRepository).save(saved.capture());
        assertThat(saved.getValue().getSubmitted_by()).isEqualTo(OTHER_AUTHOR);
        assertThat(saved.getValue().getStatus()).isEqualTo("submitted");
    }

    @Test
    void aNewPaperNeedsItsFile() throws Exception {
        // Reviewers would have nothing to read
        for (String body : List.of("{\"title\":\"No file\"}", "{\"title\":\"No file\",\"submission_file\":\" \"}")) {
            mvc.perform(post("/api/papers").header("Authorization", as(OWNER, "Author"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Please upload the paper file"));
        }
        verify(paperRepository, never()).save(any());
    }

    @Test
    void anAuthorCannotListSomeoneElsesPapers() throws Exception {
        mvc.perform(get("/api/papers/user/" + OWNER).header("Authorization", as(OTHER_AUTHOR, "Author")))
                .andExpect(status().isForbidden());
        verify(paperRepository, never()).findBySubmittedBy(any());
    }

    @Test
    void anAuthorCanListTheirOwnPapersAndAChairCanListAnyones() throws Exception {
        when(paperRepository.findBySubmittedBy(OWNER)).thenReturn(List.of(paperOwnedBy(OWNER)));

        mvc.perform(get("/api/papers/user/" + OWNER).header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/papers/user/" + OWNER).header("Authorization", as(2, "Chair")))
                .andExpect(status().isOk());
    }

    @Test
    void anAuthorCannotDeleteSomeoneElsesPaper() throws Exception {
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paperOwnedBy(OWNER)));

        mvc.perform(delete("/api/papers/1").header("Authorization", as(OTHER_AUTHOR, "Author")))
                .andExpect(status().isForbidden());
        verify(paperRepository, never()).deleteById(any());
    }

    @Test
    void theOwnerCanDeleteTheirPaper() throws Exception {
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paperOwnedBy(OWNER)));

        mvc.perform(delete("/api/papers/1").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isNoContent());
        // Its co-author and keyword rows belong to it, so they go first (the database refuses otherwise)
        InOrder order = inOrder(authorRepository, paperKeywordRepository, paperRepository);
        order.verify(authorRepository).deleteByPaperId(1L);
        order.verify(paperKeywordRepository).deleteByPaperId(1L);
        order.verify(paperRepository).deleteById(1L);
    }

    @Test
    void aPaperAlreadyWithReviewersCantBeWithdrawn() throws Exception {
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paperOwnedBy(OWNER)));
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(new ReviewAssignment()));

        mvc.perform(delete("/api/papers/1").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This paper is already with its reviewers, so it can't be withdrawn; ask the Chair"));
        verify(paperRepository, never()).deleteById(any());
        verify(authorRepository, never()).deleteByPaperId(any());
    }

    @Test
    void anAuthorCannotAmendSomeoneElsesPaper() throws Exception {
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paperOwnedBy(OWNER)));

        mvc.perform(post("/api/papers/1/amend").header("Authorization", as(OTHER_AUTHOR, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hijacked\"}"))
                .andExpect(status().isForbidden());
        verify(paperRepository, never()).save(any());
    }

    @Test
    void aPaperIsVisibleToItsOwnerAndItsAssignedReviewerOnly() throws Exception {
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paperOwnedBy(OWNER)));
        Reviewer reviewer = new Reviewer();
        reviewer.setReviewer_id(30L);
        reviewer.setUser_id(3L);
        when(reviewerRepository.findByUserId(3L)).thenReturn(Optional.of(reviewer));
        ReviewAssignment assignment = new ReviewAssignment();
        assignment.setPaper_id(1L);
        assignment.setReviewer_id(30L);
        when(reviewAssignmentRepository.findByPaperId(1L)).thenReturn(List.of(assignment));

        mvc.perform(get("/api/papers/1").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/papers/1").header("Authorization", as(3, "Reviewer")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/papers/1").header("Authorization", as(OTHER_AUTHOR, "Author")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/papers/1").header("Authorization", as(8, "Reviewer")))
                .andExpect(status().isForbidden());
    }

    // The Chair's review setup changes only the status; the rest of the paper must stay
    @Test
    void changingTheStatusKeepsTheRestOfThePaper() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setStatus("submitted");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(put("/api/papers/1").header("Authorization", as(2L, "Chair"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"Under Review\",\"submitted_by\":99}"))
                .andExpect(status().isOk());

        assertThat(paper.getTitle()).isEqualTo("Paper");
        assertThat(paper.getStatus()).isEqualTo("under_review");
        assertThat(paper.getSubmitted_by()).isEqualTo(OWNER);
    }

    // A paper naming one conference and another conference's track showed up in the wrong lists
    @Test
    void aNewPaperTakesItsConferenceFromItsTrack() throws Exception {
        track3InConference1();

        submit("{\"title\":\"Mine\",\"track_id\":3,\"conference_id\":9,\"submission_file\":\"mine.pdf\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conference_id").value(1));
    }

    @Test
    void aNewPaperNeedsATrackThatExists() throws Exception {
        when(trackRepository.findById(77L)).thenReturn(Optional.empty());

        for (String body : List.of("{\"title\":\"Mine\",\"track_id\":77,\"submission_file\":\"mine.pdf\"}",
                "{\"title\":\"Mine\",\"submission_file\":\"mine.pdf\"}")) {
            submit(body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Please choose a track"));
        }
        verify(paperRepository, never()).save(any());
    }

    // The conference form says its deadlines control the workflow, but papers were taken at any time
    @Test
    void noNewPapersAfterTheSubmissionDeadline() throws Exception {
        track3InConference1().setSubmission_deadline(daysFromToday(-1));

        submit("{\"title\":\"Late\",\"track_id\":3,\"submission_file\":\"late.pdf\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("closed")));
        verify(paperRepository, never()).save(any());
    }

    @Test
    void theLateSubmissionDeadlineKeepsSubmissionsOpenUntilItPasses() throws Exception {
        Conference conference = track3InConference1();
        conference.setSubmission_deadline(daysFromToday(-3));
        conference.setLate_submission_deadline(daysFromToday(0));

        submit("{\"title\":\"Just in time\",\"track_id\":3,\"submission_file\":\"late.pdf\"}")
                .andExpect(status().isCreated());

        conference.setLate_submission_deadline(daysFromToday(-1));
        submit("{\"title\":\"Too late\",\"track_id\":3,\"submission_file\":\"late.pdf\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void aFinishedConferenceTakesNoPapers() throws Exception {
        track3InConference1().setStatus("completed");

        submit("{\"title\":\"After\",\"track_id\":3,\"submission_file\":\"after.pdf\"}")
                .andExpect(status().isConflict());
        verify(paperRepository, never()).save(any());
    }

    // The page leaves the file out when the author keeps it, and the amend wiped it
    @Test
    void amendingWithoutANewFileKeepsTheCurrentFile() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setTrack_id(3L);
        paper.setSubmission_file("first.docx");
        paper.setFile_type("DOCX");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));
        track3InConference1();

        mvc.perform(post("/api/papers/1/amend").header("Authorization", as(OWNER, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Better\",\"abstractText\":\"Now clearer\",\"track_id\":3,\"file_type\":\"PDF\"}"))
                .andExpect(status().isOk());

        assertThat(paper.getTitle()).isEqualTo("Better");
        assertThat(paper.getSubmission_file()).isEqualTo("first.docx");
        assertThat(paper.getFile_type()).isEqualTo("DOCX");
        assertThat(paper.getStatus()).isEqualTo("submitted");
    }

    @Test
    void amendingIntoAnotherTrackMovesThePaperToThatTracksConference() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setTrack_id(8L);
        paper.setConference_id(2L);
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));
        track3InConference1();

        mvc.perform(post("/api/papers/1/amend").header("Authorization", as(OWNER, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Moved\",\"track_id\":3,\"submission_file\":\"new.pdf\",\"file_type\":\"PDF\"}"))
                .andExpect(status().isOk());

        assertThat(paper.getTrack_id()).isEqualTo(3L);
        assertThat(paper.getConference_id()).isEqualTo(1L);
        assertThat(paper.getSubmission_file()).isEqualTo("new.pdf");
    }

    // The amended paper pointed at the new file and the old one stayed on disk for good
    @Test
    void amendingWithANewFileRemovesTheOldOne() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setSubmission_file("first.pdf");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/papers/1/amend").header("Authorization", as(OWNER, "Author"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"submission_file\":\"second.pdf\",\"file_type\":\"PDF\"}"))
                .andExpect(status().isOk());

        InOrder order = inOrder(paperRepository, uploadedFiles);
        order.verify(paperRepository).save(paper);
        order.verify(uploadedFiles).deleteIfUnused("first.pdf");
        verify(uploadedFiles, never()).deleteIfUnused("second.pdf");
    }

    @Test
    void amendingWithoutANewFileDeletesNothing() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setSubmission_file("first.pdf");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));
        when(paperRepository.save(any(Paper.class))).thenAnswer(inv -> inv.getArgument(0));

        mvc.perform(post("/api/papers/1/amend").header("Authorization", as(OWNER, "Author"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Better\"}"))
                .andExpect(status().isOk());

        verify(uploadedFiles, never()).deleteIfUnused(any());
    }

    @Test
    void withdrawingAPaperRemovesItsFile() throws Exception {
        Paper paper = paperOwnedBy(OWNER);
        paper.setSubmission_file("first.pdf");
        when(paperRepository.findById(1L)).thenReturn(Optional.of(paper));

        mvc.perform(delete("/api/papers/1").header("Authorization", as(OWNER, "Author")))
                .andExpect(status().isNoContent());

        InOrder order = inOrder(paperRepository, uploadedFiles);
        order.verify(paperRepository).deleteById(1L);
        order.verify(uploadedFiles).deleteIfUnused("first.pdf");
    }
}
