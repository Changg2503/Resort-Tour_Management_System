package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import lombok.experimental.FieldDefaults;

/** POST /api/admin/hang-cho-xoa/{id}/hoan — lý do tạm hoãn (khiếu nại, tra soát giao dịch...). */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
@ToString
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TamHoanXoaRequest {

    @NotBlank(message = "Vui lòng nhập lý do tạm hoãn")
    @Size(max = 255, message = "Lý do tối đa 255 ký tự")
    String reason;
}
