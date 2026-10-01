package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * UC01 — gửi lại email xác thực. message luôn giống nhau (chống dò email tồn tại).
 * devVerificationLink chỉ có ở dev mode và khi thực sự sinh link mới.
 */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ResendVerificationResponse {
    String message;
    String devVerificationLink;
}
