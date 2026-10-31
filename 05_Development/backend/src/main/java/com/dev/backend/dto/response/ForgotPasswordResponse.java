package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * UC01 — quên mật khẩu. message luôn giống nhau (không tiết lộ email có tồn tại hay không).
 * Không bao giờ trả mật khẩu tạm trong response — chỉ gửi qua email (dev mode: xem log email).
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ForgotPasswordResponse {
    String message;
}
