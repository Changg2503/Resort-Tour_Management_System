package com.dev.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * UC18 — Khách chỉnh sửa đánh giá tour đã gửi trước đó.
 *
 * @trace UC18 | BR-BIZ-37, BR-BIZ-38
 */
@Data
public class CapNhatDanhGiaRequest {

    /** Số sao 1-5 */
    @NotNull(message = "Vui lòng chọn số sao đánh giá")
    @Min(value = 1, message = "Tối thiểu 1 sao")
    @Max(value = 5, message = "Tối đa 5 sao")
    private Integer rating;

    /** Nhận xét tự do (tùy chọn) */
    @Size(max = 2000, message = "Nội dung đánh giá tối đa 2000 ký tự")
    private String comment;
}
