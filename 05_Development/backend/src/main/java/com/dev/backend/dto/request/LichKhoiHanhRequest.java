package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.DepartureStatus;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/** UC04 — Tạo / cập nhật lịch khởi hành của tour (tồn kho chỗ). */
@Data
public class LichKhoiHanhRequest {

    @NotNull(message = "Ngày khởi hành là bắt buộc")
    private LocalDate departureDate;

    private LocalTime departureTime;

    /** BR-LEGAL-19: sức chứa tối đa — chỉ Admin/Manager được thay đổi. */
    @NotNull(message = "Sức chứa là bắt buộc")
    @Min(value = 1, message = "Sức chứa tối thiểu 1")
    @Max(value = 500, message = "Sức chứa tối đa 500")
    private Integer capacity;

    /** ID tài khoản TOUR_GUIDE được phân công (có thể để trống). */
    private String guideId;

    /** Chỉ dùng khi cập nhật: SCHEDULED / CANCELLED / DEPARTED / COMPLETED. */
    private DepartureStatus status;
}
