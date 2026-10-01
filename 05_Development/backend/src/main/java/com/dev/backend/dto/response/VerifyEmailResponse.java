package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.UserStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

/** UC01 bước 8 — xác thực email thành công. */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VerifyEmailResponse {
    String userId;
    String email;
    UserStatus status;
    LocalDateTime emailVerifiedAt;
}
