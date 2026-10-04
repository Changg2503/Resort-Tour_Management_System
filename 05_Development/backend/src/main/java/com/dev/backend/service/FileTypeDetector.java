package com.dev.backend.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * BR-TECH-07: nhận diện loại file theo magic bytes (chữ ký đầu file), KHÔNG tin Content-Type/tên file do client gửi.
 * Chỉ hỗ trợ JPG, PNG, WEBP, PDF.
 */
@Component
public class FileTypeDetector {

    public enum DetectedFileType {
        JPEG("image/jpeg", "jpg", Set.of("jpg", "jpeg")),
        PNG("image/png", "png", Set.of("png")),
        WEBP("image/webp", "webp", Set.of("webp")),
        PDF("application/pdf", "pdf", Set.of("pdf"));

        private final String mimeType;
        private final String defaultExtension;
        private final Set<String> extensions;

        DetectedFileType(String mimeType, String defaultExtension, Set<String> extensions) {
            this.mimeType = mimeType;
            this.defaultExtension = defaultExtension;
            this.extensions = extensions;
        }

        public String getMimeType() {
            return mimeType;
        }

        public String getDefaultExtension() {
            return defaultExtension;
        }

        public Set<String> getExtensions() {
            return extensions;
        }

        public static Optional<DetectedFileType> fromMime(String mime) {
            if (mime == null) return Optional.empty();
            for (DetectedFileType t : values()) {
                if (t.mimeType.equalsIgnoreCase(mime)) return Optional.of(t);
            }
            return Optional.empty();
        }
    }

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP = {'W', 'E', 'B', 'P'};
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};

    /** Loại file thực tế theo magic bytes; empty nếu không thuộc danh sách cho phép. */
    public Optional<DetectedFileType> detect(byte[] content) {
        if (content == null || content.length < 4) return Optional.empty();
        if (startsWith(content, 0, JPEG_MAGIC)) return Optional.of(DetectedFileType.JPEG);
        if (startsWith(content, 0, PNG_MAGIC)) return Optional.of(DetectedFileType.PNG);
        if (startsWith(content, 0, RIFF) && startsWith(content, 8, WEBP)) return Optional.of(DetectedFileType.WEBP);
        if (startsWith(content, 0, PDF_MAGIC)) return Optional.of(DetectedFileType.PDF);
        return Optional.empty();
    }

    /** Phần mở rộng (chữ thường, không dấu chấm) của tên file gốc; null nếu không có. */
    public static String extensionOf(String filename) {
        if (filename == null) return null;
        String name = filename;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return null;
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** BR-TECH-07: phần mở rộng phải khớp loại file thực tế (chống đổi đuôi .exe -> .jpg). */
    public boolean extensionMatches(DetectedFileType type, String filename) {
        String ext = extensionOf(filename);
        return type != null && ext != null && type.getExtensions().contains(ext);
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        if (data.length < offset + prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) return false;
        }
        return true;
    }
}
