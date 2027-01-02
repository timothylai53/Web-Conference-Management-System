package com.webcrafters.confease_backend.service;

import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Pattern;

/**
 * Tidies the upload folder once a paper or payment stops using a file. Papers and payments name
 * their file in requests, so a file goes only when nothing names it and only from the upload folder.
 */
@Component
public class UploadedFiles {

    private static final Logger log = LoggerFactory.getLogger(UploadedFiles.class);
    // The names FileController hands out: no "/", "\" or leading "."
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    private final Path uploadDir;
    private final PaperRepository paperRepository;
    private final PaymentRepository paymentRepository;

    public UploadedFiles(@Value("${app.upload-dir:uploads}") String uploadDir,
                         PaperRepository paperRepository,
                         PaymentRepository paymentRepository) {
        this.uploadDir = Paths.get(uploadDir);
        this.paperRepository = paperRepository;
        this.paymentRepository = paymentRepository;
    }

    /** Deletes the stored file unless a paper or payment still names it. A failure is logged, never thrown. */
    public void deleteIfUnused(String filename) {
        if (filename == null || !SAFE_NAME.matcher(filename).matches()) {
            return;
        }
        if (!paperRepository.findBySubmissionFile(filename).isEmpty()
                || !paymentRepository.findByReceiptFile(filename).isEmpty()) {
            return;
        }
        try {
            Files.deleteIfExists(uploadDir.resolve(filename));
        } catch (IOException e) {
            log.warn("Could not delete the unused upload {}: {}", filename, e.getMessage());
        }
    }
}
