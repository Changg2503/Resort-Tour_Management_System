package com.dev.backend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Kiểm tra DB đã chạy migration V2 (Module 1) chưa — chạy TRƯỚC khi web server nhận request.
 *
 * Bối cảnh: entity đã có các cột mới (failed_login_count, deleted_at, ...). Nếu DB local vẫn là schema cũ,
 * mọi truy vấn nguoi_dung lỗi "Unknown column" và API đăng nhập trả 500 "Lỗi hệ thống".
 *
 * - app.migration.auto-apply=true (mặc định ở profile dev): tự chạy V2 (bản sao trong classpath
 *   db/migration/V2__module1_security_fix.sql — phải giống hệt database/migrations/, có test kiểm tra).
 * - false (prod): dừng khởi động với thông báo rõ ràng, yêu cầu DBA chạy migration (không tự sửa DB thật).
 */
@Component
@ConditionalOnProperty(name = "app.migration.schema-guard", havingValue = "true", matchIfMissing = true)
@Slf4j
public class SchemaMigrationGuard implements SmartInitializingSingleton {

    static final String V2_SCRIPT = "db/migration/V2__module1_security_fix.sql";

    /** Mã lỗi MySQL coi như "đã có rồi" khi chạy lại một phần: cột/bảng/khóa/constraint trùng. */
    private static final Set<Integer> ALREADY_APPLIED_CODES = Set.of(1060, 1050, 1061, 1826, 1022, 1304);

    private final JdbcTemplate jdbcTemplate;
    private final boolean autoApply;

    public SchemaMigrationGuard(JdbcTemplate jdbcTemplate,
                                @Value("${app.migration.auto-apply:false}") boolean autoApply) {
        this.jdbcTemplate = jdbcTemplate;
        this.autoApply = autoApply;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (isV2Applied()) {
            return;
        }
        if (!autoApply) {
            throw new IllegalStateException("""
                    CSDL chưa chạy migration Module 1 (V2): thiếu cột nguoi_dung.failed_login_count / bảng refresh_token.
                    Hãy chạy file 05_Development/database/migrations/V2__module1_security_fix.sql \
                    (hoặc bật app.migration.auto-apply=true ở môi trường dev) rồi khởi động lại.""");
        }
        log.warn("[SchemaMigrationGuard] CSDL chưa có migration V2 — tự động chạy {} (profile dev)", V2_SCRIPT);
        int executed = applyV2();
        if (!isV2Applied()) {
            throw new IllegalStateException("Đã chạy migration V2 nhưng CSDL vẫn thiếu cột/bảng mới — kiểm tra log ở trên.");
        }
        log.warn("[SchemaMigrationGuard] Đã áp dụng migration V2 thành công ({} câu lệnh).", executed);
    }

    boolean isV2Applied() {
        Integer cols = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() "
                        + "AND table_name = 'nguoi_dung' AND column_name IN ('failed_login_count','deleted_at','must_change_password')",
                Integer.class);
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name IN ('refresh_token','nhat_ky_kiem_toan')",
                Integer.class);
        return cols != null && cols == 3 && tables != null && tables == 2;
    }

    private int applyV2() {
        String script;
        try (InputStream in = new ClassPathResource(V2_SCRIPT).getInputStream()) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được " + V2_SCRIPT, e);
        }
        int n = 0;
        for (String stmt : splitStatements(script)) {
            try {
                jdbcTemplate.execute(stmt);
                n++;
            } catch (RuntimeException ex) {
                Integer code = mysqlErrorCode(ex);
                if (code != null && ALREADY_APPLIED_CODES.contains(code)) {
                    log.info("[SchemaMigrationGuard] Bỏ qua (đã có): {}", firstLine(stmt));
                    continue;
                }
                throw new IllegalStateException("Migration V2 lỗi ở câu lệnh: " + firstLine(stmt)
                        + " — " + ex.getMessage(), ex);
            }
        }
        return n;
    }

    /**
     * Tách script MySQL thành từng câu lệnh: hỗ trợ "DELIMITER $$" (stored procedure), bỏ dòng chú thích
     * và câu "USE ..." (dùng DB của datasource hiện tại, không phải tên DB viết cứng trong file).
     */
    static List<String> splitStatements(String script) {
        List<String> out = new ArrayList<>();
        String delimiter = ";";
        StringBuilder cur = new StringBuilder();
        for (String raw : script.replace("\r\n", "\n").split("\n")) {
            String line = raw.strip();
            if (cur.isEmpty() && (line.isEmpty() || line.startsWith("--"))) {
                continue;
            }
            if (line.toUpperCase(Locale.ROOT).startsWith("DELIMITER ")) {
                delimiter = line.substring("DELIMITER ".length()).strip();
                continue;
            }
            cur.append(raw).append('\n');
            if (line.endsWith(delimiter)) {
                String stmt = cur.toString().strip();
                stmt = stmt.substring(0, stmt.length() - delimiter.length()).strip();
                cur.setLength(0);
                if (!stmt.isEmpty() && !stmt.toUpperCase(Locale.ROOT).startsWith("USE ")) {
                    out.add(stmt);
                }
            }
        }
        return out;
    }

    private static Integer mysqlErrorCode(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && sql.getErrorCode() != 0) {
                return sql.getErrorCode();
            }
        }
        return null;
    }

    private static String firstLine(String stmt) {
        String first = stmt.lines().filter(l -> !l.strip().startsWith("--")).findFirst().orElse(stmt);
        return first.length() > 120 ? first.substring(0, 120) + "..." : first;
    }
}
