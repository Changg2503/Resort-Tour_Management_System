package com.dev.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** POST /api/admin/staff — UC03 tạo tài khoản nhân viên. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaffCreateRequest {

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    String fullName;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    // W2-m5: domain dành riêng cho tài khoản đã ẩn danh (UC05)
    @jakarta.validation.constraints.Pattern(regexp = "^(?i)(?!.*@anonymized\\.local$).*$", message = "Email không hợp lệ")
    @Size(max = 190, message = "Email tối đa 190 ký tự")
    String email;

    @Pattern(regexp = "^((0|\\+84)\\d{9,10})?$", message = "Số điện thoại không hợp lệ")
    String phone;

    /** RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN */
    @NotBlank(message = "Vui lòng chọn vai trò")
    String roleCode;
}
