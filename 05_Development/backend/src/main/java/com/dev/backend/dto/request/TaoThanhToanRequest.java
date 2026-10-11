package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Khách có tài khoản mở lại đơn đang chờ thanh toán (từ "Đặt chỗ của tôi") để lấy lại QR. */
@Getter
@Setter
@NoArgsConstructor
public class TaoThanhToanRequest {

    @NotNull(message = "Loại đơn là bắt buộc")
    private LoaiThanhToan loai;

    /** dat_phong.id hoặc dat_tour.id */
    @NotBlank(message = "Mã đơn là bắt buộc")
    private String doiTuongId;

    public enum LoaiThanhToan { DAT_PHONG, DAT_TOUR }
}
