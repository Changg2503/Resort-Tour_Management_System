package com.dev.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * UC18 — Guest gửi đánh giá tour sau khi hoàn thành.
 * BR-BIZ-35: chỉ cho phép sau khi tour COMPLETED.
 * BR-BIZ-36: mỗi booking chỉ được 1 review.
 */
@Data
public class DanhGiaRequest {

    /** ID của DatTour (booking tour) đang được đánh giá. */
    @NotBlank(message = "Vui lòng cung cấp booking tour cần đánh giá")
    private String datTourId;

    /** Số sao 1-5 */
    @NotNull(message = "Vui lòng chọn số sao đánh giá")
    @Min(value = 1, message = "Tối thiểu 1 sao")
    @Max(value = 5, message = "Tối đa 5 sao")
    private Integer rating;

    /** Nhận xét tự do (tùy chọn) */
    @Size(max = 2000, message = "Nội dung đánh giá tối đa 2000 ký tự")
    private String comment;
}
