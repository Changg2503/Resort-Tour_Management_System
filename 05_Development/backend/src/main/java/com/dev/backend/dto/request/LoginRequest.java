package com.dev.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** UC01 — đăng nhập. Không áp @StrongPassword ở đây (tài khoản cũ có thể còn mật khẩu theo chuẩn cũ). */
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LoginRequest {

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không đúng định dạng")
    @Size(max = 190, message = "Email tối đa 190 ký tự")
    String email;

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(max = 128, message = "Mật khẩu quá dài")   // chặn chuỗi cực dài làm chậm BCrypt
    String password;
}
