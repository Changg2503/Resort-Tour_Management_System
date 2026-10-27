package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** POST /api/admin/hang-cho-xoa/{id}/yeu-cau-xoa-ngay — ghi chú cách lễ tân đã xác minh khách. */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class YeuCauXoaNgayRequest {

    @NotBlank(message = "Vui lòng ghi cách đã xác minh khách (vd: đối chiếu CCCD với mã đơn)")
    @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
    String note;
}
