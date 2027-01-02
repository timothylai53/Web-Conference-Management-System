package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Payment;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Papers and payments name their file, and the names come from requests. A file is removed only
 * when nothing names it any more, and only inside the upload folder.
 */
class UploadedFilesTest {

    @TempDir
    Path root;

    private final PaperRepository papers = mock(PaperRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);

    private UploadedFiles files() throws IOException {
        Path uploads = Files.createDirectories(root.resolve("uploads"));
        return new UploadedFiles(uploads.toString(), papers, payments);
    }

    private Path stored(String name) throws IOException {
        return Files.writeString(root.resolve("uploads").resolve(name), "content");
    }

    @Test
    void anUploadNothingNamesAnyMoreIsDeleted() throws IOException {
        UploadedFiles files = files();
        Path old = stored("old.pdf");

        files.deleteIfUnused("old.pdf");

        assertThat(old).doesNotExist();
    }

    @Test
    void aFileAnotherPaperOrAPaymentStillNamesIsKept() throws IOException {
        UploadedFiles files = files();
        Path shared = stored("shared.pdf");
        Path receipt = stored("receipt.png");
        when(papers.findBySubmissionFile("shared.pdf")).thenReturn(List.of(new Paper()));
        when(payments.findByReceiptFile("receipt.png")).thenReturn(List.of(new Payment()));

        files.deleteIfUnused("shared.pdf");
        files.deleteIfUnused("receipt.png");

        assertThat(shared).exists();
        assertThat(receipt).exists();
    }

    @Test
    void nothingOutsideTheUploadFolderIsEverDeleted() throws IOException {
        UploadedFiles files = files();
        Path outside = Files.writeString(root.resolve("secret.txt"), "keep me");

        files.deleteIfUnused("../secret.txt");
        files.deleteIfUnused(outside.toString());

        assertThat(outside).exists();
    }

    @Test
    void aMissingFileOrNoNameIsFine() throws IOException {
        UploadedFiles files = files();

        files.deleteIfUnused("gone.pdf");
        files.deleteIfUnused(null);
        files.deleteIfUnused("");
    }
}
