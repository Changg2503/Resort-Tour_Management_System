package com.dev.backend.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * BR-BIZ-01 / BR01-1: mật khẩu 8–64 ký tự, có ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số.
 * null được coi là hợp lệ -> kết hợp với @NotBlank nếu bắt buộc.
 */
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {
    String message() default "Mật khẩu phải từ 8–64 ký tự (tối đa 72 byte), gồm chữ hoa, chữ thường và chữ số";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
