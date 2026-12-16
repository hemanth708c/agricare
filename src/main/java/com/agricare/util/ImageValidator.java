package com.agricare.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Validates uploaded leaf images using size limits, MIME checks, and binary magic-byte inspection.
 */
public final class ImageValidator {

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L; // 10 MB
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/pjpeg", "image/png", "image/webp"
    );

    private ImageValidator() {
    }

    public static final class ValidatedImage {
        private final String safeFilename;
        private final String originalFilename;
        private final String extension;
        private final String canonicalMimeType;

        public ValidatedImage(String safeFilename, String originalFilename, String extension, String canonicalMimeType) {
            this.safeFilename = safeFilename;
            this.originalFilename = originalFilename;
            this.extension = extension;
            this.canonicalMimeType = canonicalMimeType;
        }

        public String getSafeFilename() {
            return safeFilename;
        }

        public String getOriginalFilename() {
            return originalFilename;
        }

        public String getExtension() {
            return extension;
        }

        public String getCanonicalMimeType() {
            return canonicalMimeType;
        }
    }

    public static ValidatedImage validate(byte[] bytes, String submittedFileName, String contentType) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("Please select a leaf image to analyze.");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image exceeds the 10 MB maximum file size limit.");
        }

        String sanitizedOriginal = sanitizeOriginalName(submittedFileName);
        String ext = extractExtension(sanitizedOriginal);
        if (!ext.isEmpty() && !ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Unsupported file extension. Allowed formats: JPG, JPEG, PNG, WEBP.");
        }

        if (contentType != null && !contentType.isBlank()) {
            String baseMime = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (!baseMime.equals("application/octet-stream") && !ALLOWED_MIME_TYPES.contains(baseMime)) {
                throw new IllegalArgumentException("Invalid file MIME type (" + baseMime + "). Upload a JPG, PNG, or WEBP image.");
            }
        }

        String detectedFormat = detectMagicFormat(bytes);
        if (detectedFormat == null) {
            throw new IllegalArgumentException("File content is not a valid JPG, PNG, or WEBP image.");
        }

        String canonicalExt;
        String canonicalMime;
        switch (detectedFormat) {
            case "JPEG":
                canonicalExt = "jpg";
                canonicalMime = "image/jpeg";
                break;
            case "PNG":
                canonicalExt = "png";
                canonicalMime = "image/png";
                break;
            case "WEBP":
                canonicalExt = "webp";
                canonicalMime = "image/webp";
                break;
            default:
                throw new IllegalArgumentException("Unsupported image format.");
        }

        String safeFilename = UUID.randomUUID().toString() + "." + canonicalExt;
        return new ValidatedImage(safeFilename, sanitizedOriginal, canonicalExt, canonicalMime);
    }

    public static String detectMagicFormat(byte[] bytes) {
        if (bytes.length < 12) {
            return null;
        }
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return "JPEG";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return "PNG";
        }
        // WEBP: RIFF....WEBP
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "WEBP";
        }
        return null;
    }

    public static Path resolveSafeUploadPath(Path uploadRoot, String filename) {
        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException("Invalid filename.");
        }
        String cleanName = Paths.get(filename).getFileName().toString();
        if (!cleanName.matches("[a-zA-Z0-9._-]+")) {
            throw new IllegalArgumentException("Filename contains disallowed characters.");
        }
        Path root = uploadRoot.toAbsolutePath().normalize();
        Path resolved = root.resolve(cleanName).normalize();
        if (!resolved.startsWith(root)) {
            throw new SecurityException("Path traversal attempt blocked.");
        }
        return resolved;
    }

    public static Path ensureUploadDirectory(String configuredDir) throws IOException {
        Path uploadRoot;
        if (configuredDir != null && !configuredDir.isBlank()) {
            uploadRoot = Paths.get(configuredDir).toAbsolutePath().normalize();
        } else {
            String envDir = System.getenv("AGRICARE_UPLOAD_DIR");
            if (envDir != null && !envDir.isBlank()) {
                uploadRoot = Paths.get(envDir).toAbsolutePath().normalize();
            } else {
                String catalinaBase = System.getProperty("catalina.base");
                if (catalinaBase != null && !catalinaBase.isBlank()) {
                    uploadRoot = Paths.get(catalinaBase, "agricare-uploads").toAbsolutePath().normalize();
                } else {
                    uploadRoot = Paths.get("uploads").toAbsolutePath().normalize();
                }
            }
        }
        Files.createDirectories(uploadRoot);
        return uploadRoot;
    }

    private static String sanitizeOriginalName(String submittedFileName) {
        if (submittedFileName == null || submittedFileName.isBlank()) {
            return "leaf-upload.jpg";
        }
        String name = Paths.get(submittedFileName.replace('\\', '/')).getFileName().toString();
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.length() > 180) {
            name = name.substring(name.length() - 180);
        }
        return name;
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
