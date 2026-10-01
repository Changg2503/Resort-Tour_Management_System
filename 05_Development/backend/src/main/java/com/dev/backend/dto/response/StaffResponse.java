package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.UserStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

/** UC03 — thông tin tài khoản nhân viên trả cho Admin/Manager. */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class StaffResponse {
    String id;
    String email;
    String fullName;
    String phone;
    UserStatus status;
    /** BR-BIZ-05: mỗi tài khoản đúng 1 vai trò. */
    String role;
    LocalDateTime lastLoginAt;
    LocalDateTime lockedUntil;
    Boolean mustChangePassword;
    LocalDateTime createdAt;

    /** Chỉ có khi EmailService ở dev mode (app.mail.mode=log); production chỉ gửi qua email. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    String temporaryPassword;

    /**
     * W1-m7: kết quả gửi email mật khẩu tạm (chỉ có ở tạo mới / reset). false = gửi lỗi, tài khoản vẫn đã tạo/reset
     * -> Admin dùng "Reset mật khẩu" để cấp lại.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    Boolean emailDelivered;
}
