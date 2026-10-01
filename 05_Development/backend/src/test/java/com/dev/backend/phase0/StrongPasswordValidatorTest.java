package com.dev.backend.phase0;

import com.dev.backend.validation.StrongPassword;
import com.dev.backend.validation.StrongPasswordValidator;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Nền chung Phase 0 — BR-BIZ-01 / BR01-1 (TC-UC01-01): mật khẩu 8–64 ký tự, có hoa + thường + số. */
class StrongPasswordValidatorTest {

    static ValidatorFactory factory;
    static Validator validator;

    record Form(@StrongPassword String password) {
    }

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    /** Chuỗi độ dài n thỏa hoa/thường/số: "Aa1" + 'x'... */
    static String ofLength(int n) {
        return "Aa1" + "x".repeat(n - 3);
    }

    @Test
    @DisplayName("TC-UC01-01 | BR-BIZ-01 | biên độ dài: 7 sai, 8 đúng, 64 đúng, 65 sai")
    void lengthBoundaries() {
        assertThat(StrongPasswordValidator.isStrong(ofLength(7))).isFalse();
        assertThat(StrongPasswordValidator.isStrong(ofLength(8))).isTrue();
        assertThat(StrongPasswordValidator.isStrong(ofLength(64))).isTrue();
        assertThat(StrongPasswordValidator.isStrong(ofLength(65))).isFalse();
        assertThat(StrongPasswordValidator.MIN_LENGTH).isEqualTo(8);
        assertThat(StrongPasswordValidator.MAX_LENGTH).isEqualTo(64);
    }

    @ParameterizedTest(name = "yếu: \"{0}\"")
    @ValueSource(strings = {
            "abcdefg1",   // thiếu hoa
            "ABCDEFG1",   // thiếu thường
            "Abcdefgh",   // thiếu số
            "12345678",   // chỉ số
            "!!!!!!!!",   // chỉ ký tự đặc biệt
            "Ab1",        // quá ngắn
            ""})
    @DisplayName("TC-UC01-01 | BR01-1 | thiếu chữ hoa / chữ thường / chữ số -> không hợp lệ")
    void weakPasswords(String pw) {
        assertThat(StrongPasswordValidator.isStrong(pw)).isFalse();
        assertThat(validator.validate(new Form(pw))).isNotEmpty();
    }

    @ParameterizedTest(name = "mạnh: \"{0}\"")
    @ValueSource(strings = {"Passw0rd", "Mật_Khẩu_2026", "aB3!@#$%^&*()", "Zz9Zz9Zz"})
    @DisplayName("TC-UC01-01 | mật khẩu đủ điều kiện -> hợp lệ")
    void strongPasswords(String pw) {
        assertThat(StrongPasswordValidator.isStrong(pw)).isTrue();
        assertThat(validator.validate(new Form(pw))).isEmpty();
    }

    @Test
    @DisplayName("TC-UC01-01 | BCrypt chỉ xử lý 72 byte: mật khẩu <= 64 ký tự nhưng > 72 byte UTF-8 (chữ có dấu) -> không hợp lệ")
    void bcrypt72ByteLimit() {
        String vn = "Aa1" + "ệ".repeat(35);   // 38 ký tự, 3 + 35*3 = 108 byte
        assertThat(vn.length()).isLessThanOrEqualTo(64);
        assertThat(StrongPasswordValidator.isStrong(vn)).isFalse();
        String ok = "Aa1" + "ệ".repeat(23);   // 3 + 69 = 72 byte
        assertThat(StrongPasswordValidator.isStrong(ok)).isTrue();
        assertThat(StrongPasswordValidator.isStrong("Aa1" + "ệ".repeat(23) + "x")).as("73 byte").isFalse();
    }

    @Test
    @DisplayName("@StrongPassword: null được coi là hợp lệ (phải kết hợp @NotBlank); isStrong(null)=false")
    void nullHandling() {
        assertThat(validator.validate(new Form(null))).isEmpty();
        assertThat(StrongPasswordValidator.isStrong(null)).isFalse();
    }

    @Test
    @DisplayName("TC-UC01-01 | thông báo lỗi tiếng Việt, nêu rõ quy tắc 8–64 ký tự")
    void message() {
        Set<ConstraintViolation<Form>> v = validator.validate(new Form("abc"));
        assertThat(v).singleElement().extracting(ConstraintViolation::getMessage).asString()
                .contains("8").contains("64").contains("chữ hoa");
    }
}
