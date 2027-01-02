package com.webcrafters.confease_backend.controller;

import com.webcrafters.confease_backend.model.Paper;
import com.webcrafters.confease_backend.model.Payment;
import com.webcrafters.confease_backend.repository.PaperRepository;
import com.webcrafters.confease_backend.repository.PaymentRepository;
import com.webcrafters.confease_backend.security.AuthUser;
import com.webcrafters.confease_backend.security.Ownership;
import com.webcrafters.confease_backend.service.UploadedFiles;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/files")
@CrossOrigin(origins = "http://localhost:4200")
public class FileController {

    // Names we hand out are a UUID plus extension; this also rules out "..", "/" and "\"
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    // Directory to store uploaded files
    private final Path uploadDir;
    private final PaperRepository paperRepository;
    private final PaymentRepository paymentRepository;
    private final Ownership ownership;
    private final UploadedFiles uploadedFiles;
    // Each user's latest upload, which they may take back if what it was for is refused
    private final Map<Long, String> latestUploads = new ConcurrentHashMap<>();

    public FileController(@Value("${app.upload-dir:uploads}") String uploadDir,
                          PaperRepository paperRepository,
                          PaymentRepository paymentRepository,
                          Ownership ownership,
                          UploadedFiles uploadedFiles) {
        this.uploadDir = Paths.get(uploadDir);
        this.paperRepository = paperRepository;
        this.paymentRepository = paymentRepository;
        this.ownership = ownership;
        this.uploadedFiles = uploadedFiles;
        try {
            // Create uploads directory if it doesn't exist
            Files.createDirectories(this.uploadDir);
        } catch (IOException e) {
            throw new RuntimeException("Could not create upload directory!", e);
        }
    }

    /**
     * Upload a paper (PDF) or a payment receipt (PDF, PNG or JPEG).
     * The type is read from the file's first bytes, not from its name.
     */
    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> uploadFile(@RequestParam("file") MultipartFile file, AuthUser currentUser) {
        Map<String, String> response = new HashMap<>();

        if (file.isEmpty()) {
            response.put("error", "Please select a file to upload");
            return ResponseEntity.badRequest().body(response);
        }

        try {
            String fileExtension = detectExtension(file);
            if (fileExtension == null) {
                response.put("error", "Only PDF, PNG and JPEG files can be uploaded");
                return ResponseEntity.badRequest().body(response);
            }
            String uniqueFilename = UUID.randomUUID() + fileExtension;

            // Save file to uploads directory
            Path filePath = uploadDir.resolve(uniqueFilename);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            latestUploads.put(currentUser.userId(), uniqueFilename);

            // Return the filename (to be saved in database)
            response.put("filename", uniqueFilename);
            response.put("originalFilename", file.getOriginalFilename());
            response.put("message", "File uploaded successfully");

            return ResponseEntity.ok(response);

        } catch (IOException e) {
            response.put("error", "Failed to upload file: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * Take back your latest upload when the paper or payment it was for is refused. A file that a
     * paper or payment names stays: the paper may have been saved although its response was lost.
     */
    @DeleteMapping("/upload/{filename}")
    public ResponseEntity<Void> takeBackUpload(@PathVariable String filename, AuthUser currentUser) {
        Ownership.require(latestUploads.remove(currentUser.userId(), filename));
        uploadedFiles.deleteIfUnused(filename);
        return ResponseEntity.noContent().build();
    }

    /**
     * Serve/Download a file by filename. A paper file is for its owner, the Chair and the
     * paper's reviewers; a receipt for the registration's owner and the Chair; anything else
     * for Admin only.
     */
    @GetMapping("/{filename}")
    public ResponseEntity<Resource> serveFile(@PathVariable String filename, AuthUser currentUser) {
        if (!SAFE_NAME.matcher(filename).matches()) {
            return ResponseEntity.badRequest().build();
        }
        Ownership.require(canView(currentUser, filename));
        try {
            Path filePath = uploadDir.resolve(filename);
            Resource resource = new UrlResource(filePath.toUri());

            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            // Determine content type
            String contentType = Files.probeContentType(filePath);
            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Delete a file. Only the owner of the paper or registration it belongs to (or Admin).
     */
    @DeleteMapping("/{filename}")
    public ResponseEntity<Map<String, String>> deleteFile(@PathVariable String filename, AuthUser currentUser) {
        Map<String, String> response = new HashMap<>();
        if (!SAFE_NAME.matcher(filename).matches()) {
            response.put("error", "Invalid file name");
            return ResponseEntity.badRequest().body(response);
        }
        Ownership.require(canDelete(currentUser, filename));

        try {
            Path filePath = uploadDir.resolve(filename);
            Files.deleteIfExists(filePath);

            response.put("message", "File deleted successfully");
            return ResponseEntity.ok(response);

        } catch (IOException e) {
            response.put("error", "Failed to delete file: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    private boolean canView(AuthUser user, String filename) {
        if (user.isAdmin()) {
            return true;
        }
        for (Paper paper : paperRepository.findBySubmissionFile(filename)) {
            if (ownership.canViewPaper(user, paper)) {
                return true;
            }
        }
        for (Payment payment : paymentRepository.findByReceiptFile(filename)) {
            if (user.hasAnyRole(AuthUser.CHAIR) || ownership.ownsRegistration(user, payment.getRegistration_id())) {
                return true;
            }
        }
        return false;
    }

    private boolean canDelete(AuthUser user, String filename) {
        if (user.isAdmin()) {
            return true;
        }
        List<Paper> papers = paperRepository.findBySubmissionFile(filename);
        List<Payment> payments = paymentRepository.findByReceiptFile(filename);
        if (papers.isEmpty() && payments.isEmpty()) {
            return false;
        }
        return papers.stream().allMatch(p -> ownership.ownsPaper(user, p))
                && payments.stream().allMatch(p -> ownership.ownsRegistration(user, p.getRegistration_id()));
    }

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private static String detectExtension(MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(8);
        }
        if (startsWith(head, PDF_MAGIC)) {
            return ".pdf";
        }
        if (startsWith(head, PNG_MAGIC)) {
            return ".png";
        }
        if (startsWith(head, JPEG_MAGIC)) {
            return ".jpg";
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(data, 0, prefix.length, prefix, 0, prefix.length);
    }
}
