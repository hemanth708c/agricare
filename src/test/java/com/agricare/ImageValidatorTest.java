package com.agricare;

import com.agricare.util.ImageValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ImageValidatorTest {

    @Test
    void acceptsValidJpegHeader() {
        byte[] fakeJpg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 1, 2, 3, 4, 5, 6, 7};
        ImageValidator.ValidatedImage result = ImageValidator.validate(fakeJpg, "tomato_leaf.jpg", "image/jpeg");
        assertEquals("jpg", result.getExtension());
        assertEquals("image/jpeg", result.getCanonicalMimeType());
        assertTrue(result.getSafeFilename().endsWith(".jpg"));
        assertNotEquals("tomato_leaf.jpg", result.getSafeFilename());
    }

    @Test
    void acceptsValidPngHeader() {
        byte[] fakePng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 1};
        ImageValidator.ValidatedImage result = ImageValidator.validate(fakePng, "leaf.png", "image/png");
        assertEquals("png", result.getExtension());
        assertEquals("image/png", result.getCanonicalMimeType());
    }

    @Test
    void acceptsValidWebpHeader() {
        byte[] fakeWebp = "RIFF1234WEBP".getBytes(StandardCharsets.US_ASCII);
        ImageValidator.ValidatedImage result = ImageValidator.validate(fakeWebp, "leaf.webp", "image/webp");
        assertEquals("webp", result.getExtension());
        assertEquals("image/webp", result.getCanonicalMimeType());
    }

    @Test
    void rejectsSpoofedTextWithJpgExtension() {
        byte[] scriptBytes = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class,
                () -> ImageValidator.validate(scriptBytes, "evil.jpg", "image/jpeg"));
    }

    @Test
    void rejectsExecutableMimeAndExtension() {
        byte[] mzBytes = "MZ\u0090\u0000\u0003\u0000\u0000\u0000\u0004\u0000\u0000\u0000".getBytes(StandardCharsets.ISO_8859_1);
        assertThrows(IllegalArgumentException.class,
                () -> ImageValidator.validate(mzBytes, "malware.exe", "application/octet-stream"));
    }

    @Test
    void blocksPathTraversal(@TempDir Path tempDir) {
        Path resolved = ImageValidator.resolveSafeUploadPath(tempDir, "../../etc/passwd");
        assertEquals(tempDir.toAbsolutePath().normalize().resolve("passwd"), resolved);
        assertThrows(IllegalArgumentException.class,
                () -> ImageValidator.resolveSafeUploadPath(tempDir, "bad$name.jpg"));
    }
}
