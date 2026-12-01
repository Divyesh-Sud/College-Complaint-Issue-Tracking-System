package com.college.complainttracker.service;

import com.college.complainttracker.model.Complaint;
import com.college.complainttracker.model.ComplaintAttachment;
import com.college.complainttracker.repository.ComplaintAttachmentRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AttachmentService {

    public static final int MAX_FILES = 3;
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    @Autowired
    private ComplaintAttachmentRepository attachmentRepository;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private Path root;

    @PostConstruct
    void init() throws IOException {
        root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    /** Drops the empty part that browsers send when no file was chosen. */
    public List<MultipartFile> nonEmpty(List<MultipartFile> files) {
        List<MultipartFile> result = new ArrayList<>();
        if (files != null) {
            for (MultipartFile file : files) {
                if (file != null && !file.isEmpty()) {
                    result.add(file);
                }
            }
        }
        return result;
    }

    /** Throws IllegalStateException with a student-friendly message if anything is wrong. */
    public void validate(List<MultipartFile> files) {
        if (files.size() > MAX_FILES) {
            throw new IllegalStateException("You can attach up to " + MAX_FILES + " photos.");
        }
        for (MultipartFile file : files) {
            if (file.getSize() > MAX_BYTES) {
                throw new IllegalStateException("\"" + displayName(file) + "\" is larger than 5 MB.");
            }
            if (detectType(file) == null) {
                throw new IllegalStateException("\"" + displayName(file)
                        + "\" is not a supported image. Use JPG, PNG, GIF or WebP.");
            }
        }
    }

    public void store(Complaint complaint, List<MultipartFile> files) {
        for (MultipartFile file : files) {
            String type = detectType(file);
            if (type == null) {
                continue; // validate() already rejected these
            }
            String storedName = UUID.randomUUID() + extensionFor(type);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, root.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException("Could not save attachment.", e);
            }

            ComplaintAttachment attachment = new ComplaintAttachment();
            attachment.setComplaint(complaint);
            attachment.setOriginalFilename(displayName(file));
            attachment.setStoredFilename(storedName);
            attachment.setContentType(type);
            attachment.setSizeBytes(file.getSize());
            attachmentRepository.save(attachment);
        }
    }

    public ComplaintAttachment findById(Long id) {
        return attachmentRepository.findById(id).orElse(null);
    }

    public Resource load(ComplaintAttachment attachment) {
        Path file = root.resolve(attachment.getStoredFilename()).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return null;
        }
        return new FileSystemResource(file);
    }

    // Decide the type from the file's first bytes, not from the name or the browser's claim.
    private String detectType(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            byte[] h = in.readNBytes(12);
            if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
                return "image/jpeg";
            }
            if (h.length >= 4 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') {
                return "image/png";
            }
            if (h.length >= 4 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8') {
                return "image/gif";
            }
            if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
                return "image/webp";
            }
        } catch (IOException e) {
            // fall through: treated as unsupported
        }
        return null;
    }

    private String extensionFor(String type) {
        return switch (type) {
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    private String displayName(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank()) {
            return "photo";
        }
        // Keep only the last path segment and drop control characters.
        name = name.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return "photo";
        }
        return name.length() > 120 ? name.substring(name.length() - 120) : name;
    }
}
