package com.dev.backend.devB;

import com.dev.backend.security.crypto.CryptoService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** BR-LEGAL-01 / TC-UC02-01: AES-256-GCM round-trip, IV ngẫu nhiên, phát hiện sửa dữ liệu. */
class CryptoServiceDevBTest {

    private final CryptoService crypto = DevBTestSupport.newCrypto();

    @Test
    void roundTripStringAndNoPlaintextInCiphertext() {
        String cccd = "079123456789";
        byte[] ct = crypto.encryptString(cccd);
        assertThat(CryptoService.isEncrypted(ct)).isTrue();
        assertThat(new String(ct, StandardCharsets.ISO_8859_1)).doesNotContain(cccd);
        assertThat(crypto.decryptToString(ct)).isEqualTo(cccd);
    }

    @Test
    void randomIvGivesDifferentCiphertext() {
        assertThat(crypto.encryptString("079123456789")).isNotEqualTo(crypto.encryptString("079123456789"));
    }

    @Test
    void roundTripBinaryFile() {
        byte[] file = DevBTestSupport.png(4096);
        assertThat(crypto.decrypt(crypto.encrypt(file))).isEqualTo(file);
    }

    @Test
    void tamperedCiphertextIsRejected() {
        byte[] ct = crypto.encryptString("079123456789");
        ct[ct.length - 1] ^= 0x01;
        assertThatThrownBy(() -> crypto.decrypt(ct)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void wrongKeyIsRejected() {
        byte[] ct = crypto.encryptString("079123456789");
        CryptoService other = DevBTestSupport.newCrypto();
        assertThatThrownBy(() -> other.decrypt(ct)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void legacyPlaintextIsNotRecognisedAsEncrypted() {
        assertThat(CryptoService.isEncrypted("079123456789".getBytes(StandardCharsets.UTF_8))).isFalse();
        assertThat(CryptoService.isEncrypted(new byte[0])).isFalse();
    }

    @Test
    void maskShowsOnlyLast4WithoutLength() {
        // BR-LEGAL-06: ****1234, không lộ độ dài (CCCD và hộ chiếu cùng dạng)
        assertThat(CryptoService.mask("079123456789")).isEqualTo("****6789");
        assertThat(CryptoService.mask("C1234567")).isEqualTo("****4567");
        assertThat(CryptoService.mask("123")).isEqualTo("****");
        assertThat(CryptoService.mask(null)).isNull();
    }

    @Test
    void idNumberHashIsKeyedHmacAndNormalized() {
        String h = crypto.idNumberHash("0791 2345-6789");
        assertThat(h).isEqualTo(crypto.idNumberHash("079123456789")).hasSize(64);
        // Không phải SHA-256 trần (chống dò ngược 10^12 giá trị CCCD)
        assertThat(h).isNotEqualTo(CryptoService.sha256Hex("079123456789"));
        // Khóa khác -> hash khác
        assertThat(DevBTestSupport.newCrypto().idNumberHash("079123456789")).isNotEqualTo(h);
        assertThat(crypto.idNumberHash(null)).isNull();
    }
}
