package com.dev.backend.service.impl;

import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.service.IdDocumentStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Lưu file giấy tờ đã mã hóa AES-256-GCM trên hệ thống file tại app.storage.id-documents-dir.
 * - Tên file do server sinh (UUID), không dùng tên file của client.
 * - Ghi ra file tạm cùng thư mục rồi move nguyên tử -> không để lại file dở dang.
 * - Quyền file 600 / thư mục 700 trên hệ POSIX.
 */
@Slf4j
@Service
public class IdDocumentStorageServiceImpl implements IdDocumentStorageService {

    /** Chống path traversal: chỉ chấp nhận "<uuid>.enc". */
    private static final Pattern KEY_PATTERN = Pattern.compile("^[0-9a-f-]{36}\\.enc$");

    private final Path baseDir;

    public IdDocumentStorageServiceImpl(@Value("${app.storage.id-documents-dir}") String dir) {
        this.baseDir = Paths.get(dir).toAbsolutePath().normalize();
    }

    @Override
    public String store(byte[] encrypted) {
        if (encrypted == null || encrypted.length == 0) {
            throw new IllegalArgumentException("Dữ liệu file rỗng");
        }
        ensureBaseDir();
        String key = UUID.randomUUID() + ".enc";
        Path target = resolve(key);
        Path tmp = null;
        try {
            tmp = Files.createTempFile(baseDir, "upload-", ".tmp");
            restrictFile(tmp);
            Files.write(tmp, encrypted);
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target);
            }
            return key;
        } catch (FileAlreadyExistsException e) {
            throw new IllegalStateException("Trùng khóa lưu trữ file", e);
        } catch (IOException e) {
            throw new UncheckedIOException("Không ghi được file giấy tờ", e);
        } finally {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                    // file tạm đã được move hoặc không còn
                }
            }
        }
    }

    @Override
    public byte[] read(String key) {
        Path p = resolve(key);
        try {
            return Files.readAllBytes(p);
        } catch (NoSuchFileException e) {
            throw new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy file giấy tờ");
        } catch (IOException e) {
            throw new UncheckedIOException("Không đọc được file giấy tờ", e);
        }
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) return;
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            // Không làm hỏng nghiệp vụ; ghi log để xử lý thủ công (không log dữ liệu nhạy cảm, chỉ key)
            log.error("Không xóa được file giấy tờ key={}: {}", key, e.getMessage());
        }
    }

    @Override
    public boolean exists(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) return false;
        return Files.isRegularFile(resolve(key));
    }

    /** Xác thực key + đảm bảo đường dẫn nằm ngay trong baseDir. */
    Path resolve(String key) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Khóa lưu trữ không hợp lệ");
        }
        Path p = baseDir.resolve(key).normalize();
        if (!baseDir.equals(p.getParent())) {
            throw new IllegalArgumentException("Khóa lưu trữ không hợp lệ");
        }
        return p;
    }

    private void ensureBaseDir() {
        try {
            if (!Files.isDirectory(baseDir)) {
                Files.createDirectories(baseDir);
                try {
                    Files.setPosixFilePermissions(baseDir, PosixFilePermissions.fromString("rwx------"));
                } catch (UnsupportedOperationException ignored) {
                    // Windows: bỏ qua
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Không tạo được thư mục lưu giấy tờ", e);
        }
    }

    private static void restrictFile(Path p) {
        try {
            Files.setPosixFilePermissions(p, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Windows hoặc FS không hỗ trợ POSIX
        }
    }
}
