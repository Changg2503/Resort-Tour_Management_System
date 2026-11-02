package com.dev.backend.security;

import com.dev.backend.security.crypto.CryptoService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * [TRACE] UC02 Hồ sơ &amp; CCCD/Hộ chiếu — mã hóa dữ liệu cá nhân (dùng chung M1, M2)
 * [LAYER] Security / crypto | [ADR] ADR-001
 * [RULE] BR-LEGAL-01 (AES-256-GCM + HMAC tra cứu), BR-LEGAL-06 (che số giấy tờ)
 */
class CryptoServiceTest {

    private static String key() {
        byte[] k = new byte[32];
        new SecureRandom().nextBytes(k);
        return Base64.getEncoder().encodeToString(k);
    }

    private final CryptoService crypto = new CryptoService(key());

    @Test
    void maHoaRoiGiaiMa_traDungBanGoc_vaBanMaKhongChuaBanRo() {
        byte[] enc = crypto.encryptString("001203001234");

        assertThat(crypto.decryptToString(enc)).isEqualTo("001203001234");
        assertThat(new String(enc, StandardCharsets.ISO_8859_1)).doesNotContain("001203001234");
        assertThat(CryptoService.isEncrypted(enc)).isTrue();
    }

    @Test
    void cungBanRo_maHoaHaiLan_raHaiBanMaKhacNhau() {
        assertThat(crypto.encryptString("001203001234")).isNotEqualTo(crypto.encryptString("001203001234"));
    }

    @Test
    void banMaBiSua_giaiMaThatBai() {
        byte[] enc = crypto.encryptString("001203001234");
        enc[enc.length - 1] ^= 0x01;

        assertThatThrownBy(() -> crypto.decryptToString(enc)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void khoaKhac_khongGiaiMaDuoc() {
        byte[] enc = crypto.encryptString("001203001234");

        assertThatThrownBy(() -> new CryptoService(key()).decryptToString(enc)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void hashTraCuu_onDinhSauChuanHoa_vaKhacSha256Tran() {
        String h1 = crypto.idNumberHash("0012-0300 1234");
        String h2 = crypto.idNumberHash("001203001234");

        assertThat(h1).isEqualTo(h2).hasSize(64);
        assertThat(h1).isNotEqualTo(CryptoService.sha256Hex("001203001234"));
        assertThat(new CryptoService(key()).idNumberHash("001203001234")).isNotEqualTo(h1);
    }

    @Test
    void cheSoGiayTo_luon4SaoVa4KyTuCuoi() {
        assertThat(CryptoService.mask("001203001234")).isEqualTo("****1234");
        assertThat(CryptoService.mask("B1234567")).isEqualTo("****4567");
        assertThat(CryptoService.mask("123")).isEqualTo("****");
        assertThat(CryptoService.mask(" ")).isNull();
    }

    @Test
    void khoaKhongPhai32Byte_tuChoiKhoiDong() {
        String khoa16 = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new CryptoService(khoa16)).isInstanceOf(IllegalStateException.class).hasMessageContaining("32 byte");
        assertThatThrownBy(() -> new CryptoService("khong-phai-base64!!")).isInstanceOf(IllegalStateException.class);
    }
}
