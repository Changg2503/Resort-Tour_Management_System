package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.List;

/**
 * UC01 — kết quả đăng nhập / refresh.
 * BR-BIZ-03: KHÔNG trả refresh token trong body (nằm trong cookie HttpOnly).
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LoginResponse {
    String accessToken;
    String tokenType;          // "Bearer"
    long expiresIn;            // giây sống của access token (900 = 15 phút)
    String email;
    String fullName;
    String phone;
    LocalDateTime lastLoginAt;
    List<String> vaiTro;
    boolean mustChangePassword; // UC03: true -> FE điều hướng /change-password
}
