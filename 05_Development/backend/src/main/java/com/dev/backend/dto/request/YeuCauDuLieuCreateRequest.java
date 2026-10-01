package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa — UC05: nhập lại mật khẩu để xác nhận. toString không in mật khẩu. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class YeuCauDuLieuCreateRequest {

    @NotBlank(message = "Vui lòng nhập mật khẩu để xác nhận")
    String password;

    @Size(max = 500, message = "Lý do tối đa 500 ký tự")
    String reason;
}
