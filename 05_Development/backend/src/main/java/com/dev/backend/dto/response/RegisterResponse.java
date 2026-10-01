package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * UC01 — kết quả đăng ký: KHÔNG cấp JWT (BR-BIZ-04: phải xác thực email trước).
 * devVerificationLink chỉ có khi EmailService.isDevMode() (email chỉ ghi ra log).
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RegisterResponse {
    NguoiDungResponse user;
    String message;
    String devVerificationLink;
}
