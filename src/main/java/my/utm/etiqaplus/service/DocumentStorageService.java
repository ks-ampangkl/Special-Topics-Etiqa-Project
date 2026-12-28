package my.utm.etiqaplus.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentStorageService {

    public record StoredFile(String originalFileName, String contentType, String storedPath) {}

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf", "image/jpeg", "image/jpg", "image/png"
    );

    private final Path uploadDir = Paths.get("uploads", "payout-docs").toAbsolutePath().normalize();

    public List<MultipartFile> filterNonEmpty(List<MultipartFile> files) {
        if (files == null) {
            return List.of();
        }
        return files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();
    }

    public String validateFiles(List<MultipartFile> nonEmptyFiles) {
        if (nonEmptyFiles.isEmpty()) {
            return "Please upload at least one supporting document (PDF, JPG, or PNG).";
        }
        for (MultipartFile file : nonEmptyFiles) {
            if (file.getSize() > MAX_FILE_SIZE_BYTES) {
                return "File '" + safeFileName(file.getOriginalFilename()) + "' exceeds the 5 MB limit.";
            }
            String originalName = safeFileName(file.getOriginalFilename());
            String ext = getExtension(originalName);
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                return "Unsupported file format for '" + originalName + "'. Allowed: PDF, JPG, PNG.";
            }
            String contentType = file.getContentType() == null
                    ? ""
                    : file.getContentType().toLowerCase(Locale.ROOT);
            if (!contentType.isEmpty() && !ALLOWED_MIME_TYPES.contains(contentType)) {
                return "Invalid file MIME type for '" + originalName + "'.";
            }
            if (!hasValidSignature(file, ext)) {
                return "File '" + originalName + "' appears corrupted or does not match its declared type.";
            }
        }
        return null;
    }

    public List<StoredFile> storeFiles(List<MultipartFile> nonEmptyFiles, List<String> writtenPaths) {
        List<StoredFile> storedFiles = new ArrayList<>();
        try {
            Files.createDirectories(uploadDir);
            for (MultipartFile file : nonEmptyFiles) {
                String cleanName = safeFileName(file.getOriginalFilename());
                String ext = getExtension(cleanName);
                String storedFileName = UUID.randomUUID() + "." + ext;
                Path target = uploadDir.resolve(storedFileName).normalize();
                if (!target.startsWith(uploadDir)) {
                    throw new IllegalStateException("Invalid file destination path.");
                }
                Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
                writtenPaths.add(target.toString());

                String mime = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
                storedFiles.add(new StoredFile(cleanName, mime, target.toString()));
            }
        } catch (IOException ex) {
            deleteQuietly(writtenPaths);
            throw new RuntimeException("Failed to store supporting document. Please try again.", ex);
        }
        return storedFiles;
    }

    public void deleteQuietly(List<String> paths) {
        for (String p : paths) {
            try {
                Files.deleteIfExists(Paths.get(p));
            } catch (IOException ignored) {
                // Best-effort rollback cleanup
            }
        }
    }

    private String safeFileName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "document";
        }
        return Paths.get(raw.replace("\\", "/")).getFileName().toString();
    }

    private String getExtension(String fileName) {
        int idx = fileName.lastIndexOf('.');
        if (idx < 0 || idx == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private boolean hasValidSignature(MultipartFile file, String ext) {
        byte[] header = new byte[4];
        try (InputStream in = file.getInputStream()) {
            int read = in.read(header);
            if ("pdf".equals(ext)) {
                return read >= 4
                        && header[0] == 0x25 && header[1] == 0x50
                        && header[2] == 0x44 && header[3] == 0x46; // %PDF
            }
            if ("png".equals(ext)) {
                return read >= 4
                        && (header[0] & 0xFF) == 0x89 && header[1] == 0x50
                        && header[2] == 0x4E && header[3] == 0x47; // .PNG
            }
            if ("jpg".equals(ext) || "jpeg".equals(ext)) {
                return read >= 3
                        && (header[0] & 0xFF) == 0xFF
                        && (header[1] & 0xFF) == 0xD8
                        && (header[2] & 0xFF) == 0xFF; // JPEG SOI
            }
        } catch (IOException ex) {
            return false;
        }
        return false;
    }
}