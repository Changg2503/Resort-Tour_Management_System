package com.dev.backend.phase0;

import com.dev.backend.security.crypto.CryptoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Nền chung Phase 0 — BR-LEGAL-01 (TC-UC02-01 phần thuật toán): AES-256-GCM, định dạng v1 = [0x01][IV 12][ct+tag 16]. */
class CryptoServiceTest {

    static final String KEY = "Q7zu6IfPajGB9wKKfa4qpGtIEZwJRppNiN94jHiRJWA=";
    static final String OTHER_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    final CryptoService crypto = new CryptoService(KEY);

    @Test
    @DisplayName("TC-UC02-01 | BR-LEGAL-01 | round-trip chuỗi CCCD mã hóa rồi giải mã ra đúng plaintext")
    void roundTripString() {
        byte[] ct = crypto.encryptString("079203001234");
        assertThat(crypto.decryptToString(ct)).isEqualTo("079203001234");
    }

    @Test
    @DisplayName("TC-UC02-01 | round-trip nhị phân (ảnh giấy tờ) và chuỗi Unicode")
    void roundTripBytesAndUnicode() {
        byte[] img = new byte[256 * 1024];
        new SecureRandom().nextBytes(img);
        assertThat(crypto.decrypt(crypto.encrypt(img))).isEqualTo(img);
        assertThat(crypto.decryptToString(crypto.encryptString("Nguyễn Văn Á – 12 Lê Lợi"))).isEqualTo("Nguyễn Văn Á – 12 Lê Lợi");
        assertThat(crypto.decryptToString(crypto.encryptString(""))).isEmpty();
    }

    @Test
    @DisplayName("TC-UC02-01 | ciphertext có định dạng v1: byte đầu 0x01, dài = 1 + 12 + n + 16, không chứa plaintext")
    void formatV1() {
        byte[] plain = "079203001234".getBytes(StandardCharsets.UTF_8);
        byte[] ct = crypto.encrypt(plain);
        assertThat(ct[0]).isEqualTo(CryptoService.VERSION_1);
        assertThat(ct).hasSize(1 + 12 + plain.length + 16);
        assertThat(CryptoService.isEncrypted(ct)).isTrue();
        assertThat(new String(ct, StandardCharsets.ISO_8859_1)).doesNotContain("079203001234");
    }

    @Test
    @DisplayName("TC-UC02-01 | IV ngẫu nhiên: mã hóa cùng plaintext 2 lần cho 2 ciphertext khác nhau (khác IV)")
    void randomIv() {
        byte[] a = crypto.encryptString("079203001234");
        byte[] b = crypto.encryptString("079203001234");
        assertThat(a).isNotEqualTo(b);
        assertThat(Arrays.copyOfRange(a, 1, 13)).isNotEqualTo(Arrays.copyOfRange(b, 1, 13));
        assertThat(crypto.decryptToString(a)).isEqualTo(crypto.decryptToString(b));
    }

    @Test
    @DisplayName("TC-UC02-01 | GCM phát hiện sửa ciphertext / IV / tag -> IllegalStateException")
    void tamperDetected() {
        byte[] ct = crypto.encryptString("079203001234");
        for (int pos : new int[]{5, 1 + 12 + 3, ct.length - 1}) {
            byte[] t = ct.clone();
            t[pos] ^= 0x01;
            assertThatThrownBy(() -> crypto.decrypt(t))
                    .as("sửa byte vị trí %d", pos)
                    .isInstanceOf(IllegalStateException.class);
        }
        byte[] truncated = Arrays.copyOf(ct, ct.length - 1);
        assertThatThrownBy(() -> crypto.decrypt(truncated)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("TC-UC02-01 | giải mã bằng khóa khác -> IllegalStateException (không trả rác)")
    void wrongKey() {
        byte[] ct = crypto.encryptString("079203001234");
        CryptoService other = new CryptoService(OTHER_KEY);
        assertThatThrownBy(() -> other.decrypt(ct)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Khóa cấu hình sai (không phải Base64 / không đủ 32 byte) -> lỗi ngay khi khởi động")
    void invalidKeyConfig() {
        assertThatThrownBy(() -> new CryptoService("không-phải-base64!!")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CryptoService(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32");
        assertThatThrownBy(() -> new CryptoService(null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CryptoService("")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Dữ liệu cũ plaintext (id_number_raw / getBytes) -> isEncrypted=false; decrypt từ chối")
    void legacyPlaintextNotEncrypted() {
        byte[] legacyCccd = "079203001234".getBytes(StandardCharsets.UTF_8);
        byte[] legacyLong = "079203001234-PASSPORT-B1234567-xxxxxxxxxxxx".getBytes(StandardCharsets.UTF_8);
        assertThat(CryptoService.isEncrypted(legacyCccd)).isFalse();
        assertThat(CryptoService.isEncrypted(legacyLong)).isFalse();
        assertThat(CryptoService.isEncrypted(null)).isFalse();
        assertThat(CryptoService.isEncrypted(new byte[0])).isFalse();
        // quá ngắn dù byte đầu = 0x01
        assertThat(CryptoService.isEncrypted(new byte[]{0x01, 2, 3})).isFalse();
        assertThatThrownBy(() -> crypto.decrypt(legacyCccd)).isInstanceOf(IllegalStateException.class);
        // ciphertext ngắn nhất hợp lệ (plaintext rỗng) = 29 byte vẫn được nhận diện
        assertThat(CryptoService.isEncrypted(crypto.encrypt(new byte[0]))).isTrue();
    }

    @Test
    @DisplayName("null đi qua an toàn: encrypt/decrypt/encryptString/decryptToString(null) = null")
    void nullSafe() {
        assertThat(crypto.encrypt(null)).isNull();
        assertThat(crypto.decrypt(null)).isNull();
        assertThat(crypto.encryptString(null)).isNull();
        assertThat(crypto.decryptToString(null)).isNull();
    }

    @Test
    @DisplayName("TC-UC02-04 | BR-LEGAL-06 | mask = '****' + 4 ký tự cuối (****1234), không lộ độ dài")
    void mask() {
        assertThat(CryptoService.mask("079203001234")).isEqualTo("****1234");
        assertThat(CryptoService.mask("B1234567")).isEqualTo("****4567");
        assertThat(CryptoService.mask("12345")).isEqualTo("****2345");
        assertThat(CryptoService.mask(" 079203001234 ")).isEqualTo("****1234");
        assertThat(CryptoService.mask("1234")).isEqualTo("****");
        assertThat(CryptoService.mask("12")).isEqualTo("****");
        assertThat(CryptoService.mask("")).isNull();
        assertThat(CryptoService.mask("   ")).isNull();
        assertThat(CryptoService.mask(null)).isNull();
        assertThat(CryptoService.mask("079203001234")).hasSameSizeAs(CryptoService.mask("B1234567"));
    }

    @Test
    @DisplayName("TC-UC02-01 | BR-LEGAL-01 | idNumberHash = HMAC-SHA256 (có khóa) trên số đã chuẩn hóa — khác SHA-256 trần, khác theo khóa")
    void idNumberHashIsKeyedHmac() throws Exception {
        String h = crypto.idNumberHash("079203001234");
        assertThat(h).matches("[0-9a-f]{64}");
        assertThat(crypto.idNumberHash(" 0792-0300 1234 ")).isEqualTo(h);
        assertThat(crypto.idNumberHash("b1234567")).isEqualTo(crypto.idNumberHash("B1234567"));
        assertThat(crypto.idNumberHash(null)).isNull();
        assertThat(h).as("không phải SHA-256 trần (dò ngược được)").isNotEqualTo(CryptoService.sha256Hex("079203001234"));
        assertThat(new CryptoService(OTHER_KEY).idNumberHash("079203001234")).as("phụ thuộc khóa").isNotEqualTo(h);

        // khóa HMAC riêng (app.crypto.hmac-key) -> hash = HMAC(hmacKey, normalized)
        byte[] hk = new byte[32];
        java.util.Arrays.fill(hk, (byte) 7);
        CryptoService withHmac = new CryptoService(KEY, Base64.getEncoder().encodeToString(hk));
        javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
        mac.init(new javax.crypto.spec.SecretKeySpec(hk, "HmacSHA256"));
        String expected = java.util.HexFormat.of().formatHex(mac.doFinal("079203001234".getBytes(StandardCharsets.UTF_8)));
        assertThat(withHmac.idNumberHash("079203001234")).isEqualTo(expected);
        assertThatThrownBy(() -> new CryptoService(KEY, Base64.getEncoder().encodeToString(new byte[16])))
                .as("khóa HMAC < 32 byte bị từ chối").isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("TC-UC02-01 | sha256Hex = 64 ký tự hex thường, vector chuẩn; normalizeIdNumber bỏ khoảng trắng/gạch + viết hoa")
    void sha256AndNormalize() {
        assertThat(CryptoService.sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(CryptoService.sha256Hex("")).hasSize(64).matches("[0-9a-f]{64}");
        assertThat(CryptoService.sha256Hex(null)).isNull();

        assertThat(CryptoService.normalizeIdNumber(" 079 203-001 234 ")).isEqualTo("079203001234");
        assertThat(CryptoService.normalizeIdNumber("b12-34 567")).isEqualTo("B1234567");
        assertThat(CryptoService.normalizeIdNumber("b1234567\t")).isEqualTo("B1234567");
        assertThat(CryptoService.normalizeIdNumber(null)).isNull();
        // cùng một số giấy tờ viết khác nhau -> cùng hash tra cứu
        assertThat(CryptoService.sha256Hex(CryptoService.normalizeIdNumber("b123-4567")))
                .isEqualTo(CryptoService.sha256Hex(CryptoService.normalizeIdNumber("B1234567")));
    }

    @Test
    @DisplayName("wipe xóa trắng mảng byte nhạy cảm; null an toàn")
    void wipe() {
        byte[] d = "079203001234".getBytes(StandardCharsets.UTF_8);
        CryptoService.wipe(d);
        assertThat(d).containsOnly((byte) 0);
        CryptoService.wipe(null);
    }

    @Test
    @DisplayName("Thread-safe: 8 luồng mã hóa/giải mã song song không lỗi")
    void concurrent() throws Exception {
        Thread[] ts = new Thread[8];
        java.util.concurrent.atomic.AtomicInteger errors = new java.util.concurrent.atomic.AtomicInteger();
        for (int i = 0; i < ts.length; i++) {
            final int n = i;
            ts[i] = new Thread(() -> {
                for (int k = 0; k < 200; k++) {
                    String p = "ID-" + n + "-" + k;
                    if (!p.equals(crypto.decryptToString(crypto.encryptString(p)))) errors.incrementAndGet();
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        assertThat(errors.get()).isZero();
    }
}
