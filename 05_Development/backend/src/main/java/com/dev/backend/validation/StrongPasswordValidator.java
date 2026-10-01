package com.dev.backend.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;

    /** Dùng lại được trong service (vd kiểm tra mật khẩu tạm sinh ra). */
    public static boolean isStrong(String value) {
        if (value == null) return false;
        int len = value.length();
        if (len < MIN_LENGTH || len > MAX_LENGTH) return false;
        // m2: BCrypt chỉ xử lý tối đa 72 byte — chữ có dấu chiếm 2-3 byte UTF-8
        if (value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) return false;
        boolean upper = false, lower = false, digit = false;
        for (char c : value.toCharArray()) {
            if (Character.isUpperCase(c)) upper = true;
            else if (Character.isLowerCase(c)) lower = true;
            else if (Character.isDigit(c)) digit = true;
        }
        return upper && lower && digit;
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || isStrong(value);
    }
}
