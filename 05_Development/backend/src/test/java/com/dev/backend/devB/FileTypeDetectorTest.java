package com.dev.backend.devB;

import com.dev.backend.service.FileTypeDetector;
import com.dev.backend.service.FileTypeDetector.DetectedFileType;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** BR-TECH-07 / TC-UC02-06: nhận diện MIME thật bằng magic bytes. */
class FileTypeDetectorTest {

    private final FileTypeDetector detector = new FileTypeDetector();

    @Test
    void detectsJpeg() {
        byte[] b = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10};
        assertThat(detector.detect(b)).contains(DetectedFileType.JPEG);
    }

    @Test
    void detectsPng() {
        assertThat(detector.detect(DevBTestSupport.png(32))).contains(DetectedFileType.PNG);
    }

    @Test
    void detectsWebp() {
        byte[] b = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);
        assertThat(detector.detect(b)).contains(DetectedFileType.WEBP);
    }

    @Test
    void detectsPdf() {
        assertThat(detector.detect("%PDF-1.7\n...".getBytes(StandardCharsets.US_ASCII))).contains(DetectedFileType.PDF);
    }

    @Test
    void rejectsOtherTypes() {
        // EXE (MZ), GIF, file text, RIFF nhưng là WAV, rỗng/null
        assertThat(detector.detect(new byte[]{'M', 'Z', (byte) 0x90, 0, 3, 0})).isEmpty();
        assertThat(detector.detect("GIF89a....".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(detector.detect("hello world".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(detector.detect("RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.ISO_8859_1))).isEmpty();
        assertThat(detector.detect(new byte[0])).isEmpty();
        assertThat(detector.detect(null)).isEmpty();
    }

    @Test
    void extensionMustMatchDetectedType() {
        assertThat(detector.extensionMatches(DetectedFileType.JPEG, "cccd.JPG")).isTrue();
        assertThat(detector.extensionMatches(DetectedFileType.JPEG, "cccd.jpeg")).isTrue();
        assertThat(detector.extensionMatches(DetectedFileType.PNG, "C:\\Users\\a\\cccd.png")).isTrue();
        assertThat(detector.extensionMatches(DetectedFileType.PNG, "cccd.jpg")).isFalse();
        assertThat(detector.extensionMatches(DetectedFileType.PDF, "cccd")).isFalse();
        assertThat(detector.extensionMatches(DetectedFileType.PDF, "cccd.pdf.exe")).isFalse();
        assertThat(detector.extensionMatches(DetectedFileType.PDF, null)).isFalse();
    }
}
