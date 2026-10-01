package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** PUT /api/admin/staff/{id} — chỉ sửa thông tin cơ bản (không đổi email/vai trò/trạng thái ở đây). */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class StaffUpdateRequest {

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 150, message = "Họ tên tối đa 150 ký tự")
    String fullName;

    @Pattern(regexp = "^((0|\\+84)\\d{9,10})?$", message = "Số điện thoại không hợp lệ")
    String phone;
}
