package com.dev.backend.devLead;

import com.dev.backend.config.SchemaMigrationGuard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaMigrationGuardTest {

    @Test
    @DisplayName("Bản V2 trong classpath giống hệt database/migrations/V2 (không lệch khi sửa 1 nơi)")
    void classpathCopyIdentical() throws Exception {
        Path canonical = Path.of("../database/migrations/V2__module1_security_fix.sql");
        Path copy = Path.of("src/main/resources/db/migration/V2__module1_security_fix.sql");
        assertThat(Files.readString(copy)).isEqualTo(Files.readString(canonical));
    }

    @Test
    @DisplayName("Tách câu lệnh: bỏ USE/chú thích, hỗ trợ DELIMITER $$ cho stored procedure")
    @SuppressWarnings("unchecked")
    void splitStatements() throws Exception {
        Method m = SchemaMigrationGuard.class.getDeclaredMethod("splitStatements", String.class);
        m.setAccessible(true);
        String sql = Files.readString(Path.of("../database/migrations/V2__module1_security_fix.sql"));
        List<String> stmts = (List<String>) m.invoke(null, sql);
        assertThat(stmts).noneMatch(s -> s.toUpperCase().startsWith("USE "));
        assertThat(stmts).anyMatch(s -> s.startsWith("ALTER TABLE nguoi_dung"));
        assertThat(stmts).anyMatch(s -> s.startsWith("CREATE TABLE refresh_token"));
        assertThat(stmts).anyMatch(s -> s.startsWith("DROP PROCEDURE IF EXISTS sp_an_danh_hoa_khach"));
        String sp = stmts.stream().filter(s -> s.startsWith("CREATE PROCEDURE sp_an_danh_hoa_khach")).findFirst().orElseThrow();
        assertThat(sp).endsWith("END").contains("UPDATE nguoi_dung").doesNotContain("$$");
        assertThat(stmts).allMatch(s -> !s.endsWith(";"));
    }
}
