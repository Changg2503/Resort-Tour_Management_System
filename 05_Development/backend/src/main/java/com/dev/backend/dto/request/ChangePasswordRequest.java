package com.dev.backend.dto.request;

import com.dev.backend.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** POST /api/user/me/change-password. toString không in mật khẩu. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ChangePasswordRequest {

    @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại")
    String currentPassword;

    // BR-BIZ-01 / BR01-1
    @NotBlank(message = "Vui lòng nhập mật khẩu mới")
    @StrongPassword
    String newPassword;
}
