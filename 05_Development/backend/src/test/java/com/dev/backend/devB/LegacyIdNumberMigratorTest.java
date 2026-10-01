package com.dev.backend.devB;

import com.dev.backend.config.LegacyIdNumberMigrator;
import com.dev.backend.security.crypto.CryptoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** BR-LEGAL-01: migrate CCCD plaintext cũ -> AES-256-GCM; rehash HMAC chỉ khi khóa đổi (không cần DB). */
class LegacyIdNumberMigratorTest {

    private static final String SELECT_REHASH = "SELECT id, id_number_encrypted, id_number_hash FROM ";

    @TempDir
    Path storageDir;

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final CryptoService crypto = DevBTestSupport.newCrypto();

    private LegacyIdNumberMigrator migrator(CryptoService c, boolean rehashEnabled) {
        return new LegacyIdNumberMigrator(jdbc, mock(PlatformTransactionManager.class), c, true, 200,
                rehashEnabled, storageDir.toString());
    }

    @SuppressWarnings("unchecked")
    private void stubRehashRows(String table, List<Object[]> rows) {
        when(jdbc.query(startsWith(SELECT_REHASH + table), any(RowMapper.class), any(), any()))
                .thenReturn(rows).thenReturn(List.of());
    }

    @Test
    @SuppressWarnings("unchecked")
    void encryptsLegacyDatPhongAndKhaiBao_thenIsIdempotent() {
        LegacyIdNumberMigrator migrator = migrator(crypto, true);
        when(jdbc.query(startsWith("SELECT id, id_number_raw"), any(RowMapper.class), any(), any()))
                .thenReturn(List.<Object[]>of(new Object[]{"dp-1", "079 123 456 789"}))
                .thenReturn(List.of());
        byte[] alreadyEncrypted = crypto.encryptString("001199000002");
        when(jdbc.query(startsWith("SELECT id, id_number_encrypted FROM khai_bao_luu_tru"), any(RowMapper.class), any(), any()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{"kb-1", "001199000001".getBytes(StandardCharsets.UTF_8)},
                        new Object[]{"kb-2", alreadyEncrypted}))
                .thenReturn(List.of());
        // Rehash: dat_phong còn hash SHA-256 trần (wave 1) -> đổi sang HMAC; ho_so_khach đã đúng -> giữ nguyên
        byte[] enc = crypto.encryptString("079123456789");
        stubRehashRows("dat_phong", List.<Object[]>of(new Object[]{"dp-9", enc, CryptoService.sha256Hex("079123456789")}));
        stubRehashRows("ho_so_khach", List.<Object[]>of(new Object[]{"hs-1", enc, crypto.idNumberHash("079123456789")}));
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        migrator.run(null);

        ArgumentCaptor<Object[]> args = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(startsWith("UPDATE dat_phong SET id_number_encrypted"), args.capture());
        Object[] dp = args.getValue();
        assertThat(crypto.decryptToString((byte[]) dp[0])).isEqualTo("079123456789");
        assertThat(dp[1]).isEqualTo(crypto.idNumberHash("079123456789"));
        assertThat(dp[2]).isEqualTo("dp-1");

        ArgumentCaptor<Object[]> kbArgs = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc, times(1)).update(startsWith("UPDATE khai_bao_luu_tru"), kbArgs.capture());
        assertThat(crypto.decryptToString((byte[]) kbArgs.getValue()[0])).isEqualTo("001199000001");
        assertThat(kbArgs.getValue()[1]).isEqualTo("kb-1");

        ArgumentCaptor<Object[]> rehash = ArgumentCaptor.forClass(Object[].class);
        verify(jdbc, times(1)).update(startsWith("UPDATE dat_phong SET id_number_hash"), rehash.capture());
        assertThat(rehash.getValue()).containsExactly(crypto.idNumberHash("079123456789"), "dp-9");
        verify(jdbc, never()).update(startsWith("UPDATE ho_so_khach"), any(Object[].class));

        // Dấu vân tay được ghi, KHÔNG chứa khóa hay CCCD
        Path fp = storageDir.resolve(".hmac-fingerprint");
        assertThat(fp).exists();

        // Lần chạy thứ 2: không còn dữ liệu cũ, khóa HMAC không đổi -> không update và KHÔNG quét/giải mã lại
        clearInvocations(jdbc);
        migrator.run(null);
        verify(jdbc, never()).update(anyString(), any(Object[].class));
        verify(jdbc, never()).query(startsWith(SELECT_REHASH), any(RowMapper.class), any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void hmacKeyChange_triggersRehashAgain() {
        stubRehashRows("dat_phong", List.of());
        stubRehashRows("ho_so_khach", List.of());
        migrator(crypto, true).rehashIfHmacKeyChanged();
        assertThat(storageDir.resolve(".hmac-fingerprint")).exists();

        // Đổi khóa (CryptoService khác) -> dấu vân tay khác -> quét lại
        clearInvocations(jdbc);
        stubRehashRows("dat_phong", List.of());
        stubRehashRows("ho_so_khach", List.of());
        migrator(DevBTestSupport.newCrypto(), true).rehashIfHmacKeyChanged();
        verify(jdbc, times(2)).query(startsWith(SELECT_REHASH), any(RowMapper.class), any(), any());
    }

    @Test
    void decryptFailure_doesNotWriteFingerprint_soNextStartRetries() throws Exception {
        CryptoService other = DevBTestSupport.newCrypto();
        // Bản mã của khóa khác -> giải mã lỗi
        stubRehashRows("dat_phong", List.<Object[]>of(new Object[]{"dp-1", other.encryptString("079123456789"), "x"}));
        stubRehashRows("ho_so_khach", List.of());

        assertThat(migrator(crypto, true).rehashIfHmacKeyChanged()).isZero();

        assertThat(Files.exists(storageDir.resolve(".hmac-fingerprint"))).isFalse();
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rehashCanBeDisabled() {
        assertThat(migrator(crypto, false).rehashIfHmacKeyChanged()).isZero();
        verify(jdbc, never()).query(anyString(), any(RowMapper.class), any(), any());
    }
}
