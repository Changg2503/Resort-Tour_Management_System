package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * PUT /api/user/me — người dùng tự cập nhật thông tin cơ bản của CHÍNH MÌNH.
 * Chống IDOR: KHÔNG có email/id — chủ thể lấy từ SecurityContext. Không đổi mật khẩu ở đây.
 */
@AllArgsConstructor
@Getter
@Setter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
@ToString
public class UpdateNguoiDungRequest {

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    String fullName;

    /** Không bắt buộc; chuỗi rỗng = xóa số điện thoại. */
    @Pattern(regexp = "^((0|\\+84)\\d{9,10})?$", message = "Số điện thoại không hợp lệ")
    String phone;
}
