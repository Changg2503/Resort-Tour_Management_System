package com.dev.backend.config;

import com.dev.backend.security.crypto.CryptoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;

/**
 * BR-LEGAL-01: chuyển dữ liệu CCCD cũ còn plaintext sang AES-256-GCM khi khởi động (chạy mỗi lần, idempotent).
 * 1) dat_phong.id_number_raw còn giá trị -> ghi id_number_encrypted + id_number_hash (nếu chưa có) rồi set NULL.
 * 2) khai_bao_luu_tru.id_number_encrypted chưa ở định dạng v1 (trước đây chỉ là getBytes UTF-8) -> mã hóa lại.
 * 3) id_number_hash của dat_phong / ho_so_khach chưa phải HMAC hiện hành (dữ liệu ghi bằng SHA-256 trần ở wave 1,
 *    hoặc sau khi đổi app.crypto.hmac-key) -> tính lại từ bản giải mã.
 *    Bước này phải giải mã mọi CCCD nên CHỈ chạy khi "dấu vân tay" khóa HMAC đổi (review wave 2 s4):
 *    fingerprint = HMAC(khóa, chuỗi cố định) — KHÔNG phải khóa, không suy ra được khóa — lưu ở file
 *    {@code <app.storage.id-documents-dir>/.hmac-fingerprint} (không đổi schema). Chưa có file / khác -> rehash rồi ghi file.
 *    Tắt hẳn: app.migration.rehash-id-numbers.enabled=false.
 * Xử lý theo lô, mỗi lô 1 transaction; phân trang theo id (keyset) nên luôn kết thúc.
 * Không log giá trị CCCD, chỉ log số bản ghi.
 */
@Slf4j
@Component
@Order(10)
public class LegacyIdNumberMigrator implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate tx;
    private final CryptoService cryptoService;
    private final boolean enabled;
    private final int batchSize;
    private final boolean rehashEnabled;
    private final Path fingerprintFile;
    /** Số dòng giải mã lỗi trong lần rehash hiện tại (ApplicationRunner chạy 1 luồng). */
    private int rehashFailures;

    static final String FINGERPRINT_FILE = ".hmac-fingerprint";
    /** Chuỗi cố định để tính dấu vân tay khóa HMAC (đổi hậu tố khi đổi thuật toán hash). */
    static final String FINGERPRINT_INPUT = "HMAC-KEY-FINGERPRINT-V1";

    public LegacyIdNumberMigrator(JdbcTemplate jdbcTemplate,
                                  PlatformTransactionManager transactionManager,
                                  CryptoService cryptoService,
                                  @Value("${app.migration.legacy-id-number.enabled:true}") boolean enabled,
                                  @Value("${app.migration.legacy-id-number.batch-size:200}") int batchSize,
                                  @Value("${app.migration.rehash-id-numbers.enabled:true}") boolean rehashEnabled,
                                  @Value("${app.storage.id-documents-dir}") String storageDir) {
        this.jdbcTemplate = jdbcTemplate;
        this.tx = new TransactionTemplate(transactionManager);
        this.cryptoService = cryptoService;
        this.enabled = enabled;
        this.batchSize = Math.max(1, batchSize);
        this.rehashEnabled = rehashEnabled;
        this.fingerprintFile = Paths.get(storageDir).toAbsolutePath().normalize().resolve(FINGERPRINT_FILE);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("[LegacyIdNumberMigrator] đã tắt (app.migration.legacy-id-number.enabled=false)");
            return;
        }
        try {
            int datPhong = migrateDatPhong();
            int khaiBao = migrateKhaiBaoLuuTru();
            int rehashed = rehashIfHmacKeyChanged();
            log.info("[LegacyIdNumberMigrator] hoàn tất: dat_phong={} bản ghi, khai_bao_luu_tru={} bản ghi, rehash HMAC={} bản ghi",
                    datPhong, khaiBao, rehashed);
        } catch (RuntimeException e) {
            // Không chặn khởi động ứng dụng; lần khởi động sau sẽ chạy lại (idempotent)
            log.error("[LegacyIdNumberMigrator] thất bại, sẽ thử lại ở lần khởi động sau: {}", e.getMessage());
        }
    }

    /** dat_phong.id_number_raw -> id_number_encrypted/hash, rồi xóa plaintext. */
    int migrateDatPhong() {
        int total = 0;
        String lastId = "";
        while (true) {
            final String after = lastId;
            List<Object[]> rows = jdbcTemplate.query(
                    "SELECT id, id_number_raw FROM dat_phong WHERE id_number_raw IS NOT NULL AND id > ? ORDER BY id LIMIT ?",
                    (rs, i) -> new Object[]{rs.getString(1), rs.getString(2)}, after, batchSize);
            if (rows.isEmpty()) break;
            Integer n = tx.execute(status -> {
                int c = 0;
                for (Object[] r : rows) {
                    String id = (String) r[0];
                    String normalized = CryptoService.normalizeIdNumber((String) r[1]);
                    if (normalized == null || normalized.isBlank()) {
                        c += jdbcTemplate.update("UPDATE dat_phong SET id_number_raw = NULL WHERE id = ?", id);
                    } else {
                        // COALESCE: nếu đã có bản mã hóa thì giữ, chỉ xóa plaintext
                        c += jdbcTemplate.update(
                                "UPDATE dat_phong SET id_number_encrypted = COALESCE(id_number_encrypted, ?), "
                                        + "id_number_hash = COALESCE(id_number_hash, ?), id_number_raw = NULL "
                                        + "WHERE id = ? AND id_number_raw IS NOT NULL",
                                cryptoService.encryptString(normalized), cryptoService.idNumberHash(normalized), id);
                    }
                }
                return c;
            });
            total += n == null ? 0 : n;
            lastId = (String) rows.get(rows.size() - 1)[0];
            if (rows.size() < batchSize) break;
        }
        if (total > 0) log.info("[LegacyIdNumberMigrator] dat_phong: đã mã hóa và xóa plaintext {} bản ghi", total);
        return total;
    }

    /** khai_bao_luu_tru.id_number_encrypted chưa phải ciphertext v1 -> mã hóa AES-256-GCM. */
    int migrateKhaiBaoLuuTru() {
        int total = 0;
        String lastId = "";
        while (true) {
            final String after = lastId;
            List<Object[]> rows = jdbcTemplate.query(
                    // Lọc sơ bộ ở DB (MySQL): chưa đủ độ dài ciphertext v1 hoặc byte đầu khác 0x01
                    "SELECT id, id_number_encrypted FROM khai_bao_luu_tru WHERE id > ? "
                            + "AND (LENGTH(id_number_encrypted) < 29 OR HEX(SUBSTRING(id_number_encrypted, 1, 1)) <> '01') "
                            + "ORDER BY id LIMIT ?",
                    (rs, i) -> new Object[]{rs.getString(1), rs.getBytes(2)}, after, batchSize);
            if (rows.isEmpty()) break;
            Integer n = tx.execute(status -> {
                int c = 0;
                for (Object[] r : rows) {
                    byte[] stored = (byte[]) r[1];
                    if (stored == null || CryptoService.isEncrypted(stored)) continue;
                    String legacy = new String(stored, StandardCharsets.UTF_8);
                    String normalized = CryptoService.normalizeIdNumber(legacy);
                    c += jdbcTemplate.update(
                            "UPDATE khai_bao_luu_tru SET id_number_encrypted = ? WHERE id = ?",
                            cryptoService.encryptString(normalized), r[0]);
                    CryptoService.wipe(stored);
                }
                return c;
            });
            total += n == null ? 0 : n;
            lastId = (String) rows.get(rows.size() - 1)[0];
            if (rows.size() < batchSize) break;
        }
        if (total > 0) log.info("[LegacyIdNumberMigrator] khai_bao_luu_tru: đã mã hóa lại {} bản ghi", total);
        return total;
    }

    /**
     * Chỉ rehash khi dấu vân tay khóa HMAC khác lần chạy trước. Ghi lại dấu vân tay khi không có dòng nào
     * giải mã lỗi (nếu lỗi — thường do sai khóa AES — lần khởi động sau sẽ thử lại).
     */
    public int rehashIfHmacKeyChanged() {
        if (!rehashEnabled) {
            log.info("[LegacyIdNumberMigrator] bỏ qua rehash (app.migration.rehash-id-numbers.enabled=false)");
            return 0;
        }
        String current = cryptoService.idNumberHash(FINGERPRINT_INPUT);
        String stored = readFingerprint();
        if (current.equals(stored)) {
            log.debug("[LegacyIdNumberMigrator] khóa HMAC không đổi, bỏ qua rehash");
            return 0;
        }
        rehashFailures = 0;
        int total = rehashIdNumbers("dat_phong") + rehashIdNumbers("ho_so_khach");
        if (rehashFailures == 0) {
            writeFingerprint(current);
        }
        return total;
    }

    private String readFingerprint() {
        try {
            return Files.isRegularFile(fingerprintFile)
                    ? Files.readString(fingerprintFile, StandardCharsets.US_ASCII).trim() : null;
        } catch (IOException e) {
            log.warn("[LegacyIdNumberMigrator] không đọc được {}: {}", FINGERPRINT_FILE, e.getMessage());
            return null;
        }
    }

    private void writeFingerprint(String value) {
        try {
            Files.createDirectories(fingerprintFile.getParent());
            Path tmp = Files.createTempFile(fingerprintFile.getParent(), "fp-", ".tmp");
            Files.writeString(tmp, value, StandardCharsets.US_ASCII);
            Files.move(tmp, fingerprintFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // Không ghi được thì lần sau rehash lại — vẫn đúng, chỉ tốn thời gian
            log.warn("[LegacyIdNumberMigrator] không ghi được {}: {}", FINGERPRINT_FILE, e.getMessage());
        }
    }

    /** Bảng được phép rehash (tên bảng không bao giờ lấy từ input bên ngoài). */
    private static final Set<String> REHASH_TABLES = Set.of("dat_phong", "ho_so_khach");

    /** BR-LEGAL-01: đồng bộ id_number_hash về HMAC-SHA256 (cryptoService.idNumberHash). */
    int rehashIdNumbers(String table) {
        if (!REHASH_TABLES.contains(table)) {
            throw new IllegalArgumentException("Bảng không hỗ trợ rehash: " + table);
        }
        int total = 0;
        int failed = 0;
        String lastId = "";
        while (true) {
            final String after = lastId;
            List<Object[]> rows = jdbcTemplate.query(
                    "SELECT id, id_number_encrypted, id_number_hash FROM " + table
                            + " WHERE id_number_encrypted IS NOT NULL AND id > ? ORDER BY id LIMIT ?",
                    (rs, i) -> new Object[]{rs.getString(1), rs.getBytes(2), rs.getString(3)}, after, batchSize);
            if (rows.isEmpty()) break;
            int[] fail = {0};
            Integer n = tx.execute(status -> {
                int c = 0;
                for (Object[] r : rows) {
                    byte[] enc = (byte[]) r[1];
                    if (!CryptoService.isEncrypted(enc)) continue;
                    String expected;
                    try {
                        expected = cryptoService.idNumberHash(cryptoService.decryptToString(enc));
                    } catch (IllegalStateException e) {
                        fail[0]++;   // sai khóa / dữ liệu hỏng: bỏ qua, chỉ đếm
                        continue;
                    }
                    if (!expected.equals(r[2])) {
                        c += jdbcTemplate.update("UPDATE " + table + " SET id_number_hash = ? WHERE id = ?", expected, r[0]);
                    }
                }
                return c;
            });
            total += n == null ? 0 : n;
            failed += fail[0];
            rehashFailures += fail[0];
            lastId = (String) rows.get(rows.size() - 1)[0];
            if (rows.size() < batchSize) break;
        }
        if (total > 0) log.info("[LegacyIdNumberMigrator] {}: đã tính lại hash HMAC cho {} bản ghi", table, total);
        if (failed > 0) log.error("[LegacyIdNumberMigrator] {}: {} bản ghi không giải mã được (sai khóa?)", table, failed);
        return total;
    }
}
