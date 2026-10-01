package com.dev.backend.devB;

import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.service.impl.IdDocumentStorageServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Lưu file giấy tờ: tạo thư mục, đọc/xóa, chống path traversal. */
class IdDocumentStorageServiceImplTest {

    @TempDir
    Path tmp;

    @Test
    void storeReadDeleteCreatesDirectory() {
        Path dir = tmp.resolve("nested/id-docs");
        IdDocumentStorageServiceImpl storage = new IdDocumentStorageServiceImpl(dir.toString());
        byte[] data = {1, 2, 3, 4, 5};

        String key = storage.store(data);

        assertThat(key).matches("^[0-9a-f-]{36}\\.enc$");
        assertThat(Files.isDirectory(dir)).isTrue();
        assertThat(storage.exists(key)).isTrue();
        assertThat(storage.read(key)).isEqualTo(data);
        // không để lại file tạm
        assertThat(dir.toFile().list()).containsExactly(key);

        storage.delete(key);
        assertThat(storage.exists(key)).isFalse();
        storage.delete(key); // idempotent
        storage.delete(null);
    }

    @Test
    void readMissingReturns404() {
        IdDocumentStorageServiceImpl storage = new IdDocumentStorageServiceImpl(tmp.toString());
        assertThatThrownBy(() -> storage.read("123e4567-e89b-12d3-a456-426614174000.enc"))
                .isInstanceOf(CommonException.class);
    }

    @Test
    void rejectsPathTraversalKeys() {
        IdDocumentStorageServiceImpl storage = new IdDocumentStorageServiceImpl(tmp.toString());
        for (String bad : new String[]{"../secret.enc", "../../etc/passwd", "/etc/passwd",
                "abc.enc", "123e4567-e89b-12d3-a456-426614174000.txt", "..%2f..%2fx.enc",
                "123e4567-e89b-12d3-a456-42661417400/.enc"}) {
            assertThatThrownBy(() -> storage.read(bad)).isInstanceOf(IllegalArgumentException.class);
            assertThat(storage.exists(bad)).isFalse();
        }
    }
}
