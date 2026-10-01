package com.dev.backend.security.crypto;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * BR-LEGAL-01: mã hóa AES-256-GCM cho số CCCD/Passport và file ảnh giấy tờ.
 *
 * Định dạng ciphertext: [1 byte version = 0x01][12 byte IV ngẫu nhiên][ciphertext + 16 byte GCM tag]
 * -> byte đầu 0x01 giúp phân biệt với dữ liệu cũ lưu plaintext (ký tự '0'-'9', 'A'-'Z').
 *
 * Khóa: app.crypto.aes-key = Base64 của đúng 32 byte. Production PHẢI truyền qua biến môi trường
 * APP_CRYPTO_AES_KEY, không commit khóa thật vào git.
 */
@Component
public class CryptoService {

    public static final byte VERSION_1 = 0x01;
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    private final SecretKey key;
    /** Khóa HMAC riêng cho hash tra cứu số giấy tờ (khác khóa AES). */
    private final SecretKey hmacKey;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * @param base64Key     app.crypto.aes-key — Base64 của 32 byte
     * @param base64HmacKey app.crypto.hmac-key — Base64 của >= 32 byte. Để trống -> dẫn xuất từ khóa AES
     *                      (HMAC(aesKey, "id-number-hash")) — chấp nhận cho dev, production nên đặt khóa riêng.
     */
    @Autowired
    public CryptoService(@Value("${app.crypto.aes-key}") String base64Key,
                         @Value("${app.crypto.hmac-key:}") String base64HmacKey) {
        byte[] raw = decodeKey(base64Key, "app.crypto.aes-key");
        if (raw.length != 32) {
            throw new IllegalStateException("app.crypto.aes-key phải là Base64 của đúng 32 byte (AES-256), hiện có " + raw.length + " byte");
        }
        this.key = new SecretKeySpec(raw, "AES");
        byte[] hraw;
        if (base64HmacKey == null || base64HmacKey.isBlank()) {
            hraw = hmac(new SecretKeySpec(raw, "HmacSHA256"), "id-number-hash".getBytes(StandardCharsets.UTF_8));
        } else {
            hraw = decodeKey(base64HmacKey, "app.crypto.hmac-key");
            if (hraw.length < 32) {
                throw new IllegalStateException("app.crypto.hmac-key phải dài tối thiểu 32 byte");
            }
        }
        this.hmacKey = new SecretKeySpec(hraw, "HmacSHA256");
    }

    /** Giữ tương thích cho test/công cụ cũ: khóa HMAC dẫn xuất từ khóa AES. */
    public CryptoService(String base64Key) {
        this(base64Key, "");
    }

    private static byte[] decodeKey(String base64, String name) {
        try {
            return Base64.getDecoder().decode(base64 == null ? "" : base64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(name + " phải là chuỗi Base64 hợp lệ", e);
        }
    }

    private static byte[] hmac(SecretKey k, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(k);
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 thất bại", e);
        }
    }

    /**
     * BR-LEGAL-01: hash tra cứu số CCCD/Passport = HMAC-SHA256(khóa bí mật, số đã chuẩn hóa), hex 64 ký tự.
     * KHÔNG dùng SHA-256 trần: CCCD chỉ có ~10^12 giá trị (và phần đầu suy ra được từ tỉnh/năm sinh/giới tính)
     * nên SHA-256 không khóa có thể dò ngược từ bản dump DB.
     */
    public String idNumberHash(String idNumber) {
        String normalized = normalizeIdNumber(idNumber);
        if (normalized == null) return null;
        return HexFormat.of().formatHex(hmac(hmacKey, normalized.getBytes(StandardCharsets.UTF_8)));
    }

    public byte[] encrypt(byte[] plaintext) {
        if (plaintext == null) return null;
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext);
            byte[] out = new byte[1 + IV_LENGTH + ct.length];
            out[0] = VERSION_1;
            System.arraycopy(iv, 0, out, 1, IV_LENGTH);
            System.arraycopy(ct, 0, out, 1 + IV_LENGTH, ct.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Mã hóa AES-GCM thất bại", e);
        }
    }

    /** Ném IllegalStateException nếu dữ liệu bị sửa (sai tag) hoặc sai khóa. */
    public byte[] decrypt(byte[] data) {
        if (data == null) return null;
        if (!isEncrypted(data)) {
            throw new IllegalStateException("Dữ liệu không đúng định dạng mã hóa v1");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, 1, IV_LENGTH));
            return cipher.doFinal(data, 1 + IV_LENGTH, data.length - 1 - IV_LENGTH);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Giải mã AES-GCM thất bại (sai khóa hoặc dữ liệu bị thay đổi)", e);
        }
    }

    public byte[] encryptString(String plaintext) {
        return plaintext == null ? null : encrypt(plaintext.getBytes(StandardCharsets.UTF_8));
    }

    public String decryptToString(byte[] data) {
        byte[] p = decrypt(data);
        return p == null ? null : new String(p, StandardCharsets.UTF_8);
    }

    /** true nếu mảng byte có dạng ciphertext v1 (dùng để nhận diện dữ liệu cũ còn plaintext). */
    public static boolean isEncrypted(byte[] data) {
        return data != null && data.length > 1 + IV_LENGTH + TAG_BITS / 8 - 1 && data[0] == VERSION_1;
    }

    /**
     * SHA-256 hex (64 ký tự, chữ thường). CHỈ dùng cho giá trị có entropy cao (token ngẫu nhiên 32 byte).
     * Số giấy tờ -> dùng {@link #idNumberHash(String)}.
     */
    public static String sha256Hex(String value) {
        if (value == null) return null;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Chuẩn hóa số giấy tờ trước khi hash: bỏ khoảng trắng/gạch, viết hoa. */
    public static String normalizeIdNumber(String idNumber) {
        if (idNumber == null) return null;
        return idNumber.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    /**
     * BR-LEGAL-06: che số giấy tờ đúng định dạng RTM `****1234` — luôn 4 dấu * + 4 ký tự cuối
     * (không lộ độ dài, nên không đoán được là CCCD hay hộ chiếu).
     */
    public static String mask(String idNumber) {
        if (idNumber == null || idNumber.isBlank()) return null;
        String v = idNumber.trim();
        if (v.length() <= 4) return "****";
        return "****" + v.substring(v.length() - 4);
    }

    /** Xóa nội dung mảng byte nhạy cảm trong bộ nhớ sau khi dùng xong. */
    public static void wipe(byte[] data) {
        if (data != null) Arrays.fill(data, (byte) 0);
    }
}
