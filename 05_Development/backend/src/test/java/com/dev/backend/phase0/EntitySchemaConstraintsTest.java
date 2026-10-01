package com.dev.backend.phase0;

import com.dev.backend.entity.BaseEntity;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.entity.RefreshToken;
import jakarta.persistence.Column;
import org.hibernate.annotations.UuidGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm tra ràng buộc dữ liệu ở mức entity + schema SQL (không cần DB):
 * TC-UC01-05 (BR-DATA-05 id UUID), TC-UC01-06 / TC-UC03-05 (BR-DATA-07 email UNIQUE), TC-UC03-01 (BR-BIZ-05 1 vai trò).
 */
class EntitySchemaConstraintsTest {

    static String schema() throws IOException {
        for (String p : new String[]{"../database/hotel_management.sql", "05_Development/database/hotel_management.sql"}) {
            Path path = Paths.get(p);
            if (Files.exists(path)) return Files.readString(path, StandardCharsets.UTF_8);
        }
        throw new IOException("Không tìm thấy hotel_management.sql (chạy test từ thư mục backend)");
    }

    static String migrationV2() throws IOException {
        return Files.readString(Paths.get("../database/migrations/V2__module1_security_fix.sql"), StandardCharsets.UTF_8);
    }

    static String createTable(String sql, String table) {
        Matcher m = Pattern.compile("CREATE TABLE\\s+`?" + table + "`?\\s*\\((.*?)\\)\\s*ENGINE", Pattern.DOTALL | Pattern.CASE_INSENSITIVE)
                .matcher(sql);
        assertThat(m.find()).as("CREATE TABLE %s", table).isTrue();
        return m.group(1);
    }

    @Test
    @DisplayName("TC-UC01-05 | BR-DATA-05 | khóa chính sinh bằng @UuidGenerator, cột CHAR(36) (String UUID)")
    void idIsUuid() throws Exception {
        var id = BaseEntity.class.getDeclaredField("id");
        assertThat(id.getType()).isEqualTo(String.class);
        assertThat(id.getAnnotation(UuidGenerator.class)).isNotNull();
        UuidGenerator gen = id.getAnnotation(UuidGenerator.class);
        // RANDOM = UUID v4 (mặc định của Hibernate); TIME = v1/v7 -> không đạt BR-DATA-05
        assertThat(gen.style()).isIn(UuidGenerator.Style.AUTO, UuidGenerator.Style.RANDOM);
        assertThat(id.getAnnotation(Column.class).length()).isEqualTo(36);
        assertThat(NguoiDung.class.getSuperclass()).isEqualTo(BaseEntity.class);

        String nd = createTable(schema(), "nguoi_dung");
        assertThat(nd).containsPattern("id\\s+CHAR\\(36\\)");
    }

    @Test
    @DisplayName("TC-UC01-06 / TC-UC03-05 | BR-DATA-07 | email UNIQUE ở entity và schema SQL")
    void emailUnique() throws Exception {
        Column email = NguoiDung.class.getDeclaredField("email").getAnnotation(Column.class);
        assertThat(email.unique()).isTrue();
        assertThat(email.nullable()).isFalse();
        assertThat(createTable(schema(), "nguoi_dung")).containsPattern("UNIQUE\\s*\\(\\s*email\\s*\\)");
    }

    @Test
    @DisplayName("TC-UC03-01 | BR-BIZ-05 | nguoi_dung_vai_tro có UNIQUE(nguoi_dung_id) ở schema mới và migration V2")
    void oneRolePerUserInSchema() throws Exception {
        assertThat(createTable(schema(), "nguoi_dung_vai_tro")).containsPattern("UNIQUE\\s*\\(\\s*nguoi_dung_id\\s*\\)");
        assertThat(migrationV2()).containsPattern("(?i)nguoi_dung_vai_tro[\\s\\S]*UNIQUE");
    }

    @Test
    @DisplayName("TC-UC01-03 | BR-BIZ-03 | refresh_token chỉ lưu hash 64 ký tự (SHA-256 hex), unique")
    void refreshTokenStoresHashOnly() throws Exception {
        Column c = RefreshToken.class.getDeclaredField("tokenHash").getAnnotation(Column.class);
        assertThat(c.length()).isEqualTo(64);
        assertThat(c.unique()).isTrue();
        assertThat(createTable(schema(), "refresh_token")).containsPattern("token_hash\\s+(CHAR|VARCHAR)\\(64\\)");
    }

    @Test
    @DisplayName("TC-UC02-03 | BR-LEGAL-05 | bảng nhat_ky_kiem_toan có đủ cột actor/action/target/ip/thời gian")
    void auditTableColumns() throws Exception {
        String t = createTable(schema(), "nhat_ky_kiem_toan");
        for (String col : new String[]{"actor_id", "actor_role", "action", "target_type", "target_id", "detail", "ip_address", "user_agent", "created_at"}) {
            assertThat(t).as("cột %s", col).contains(col);
        }
        assertThat(NhatKyKiemToan.class.getDeclaredField("detail").getAnnotation(Column.class).length()).isEqualTo(1000);
    }
}
