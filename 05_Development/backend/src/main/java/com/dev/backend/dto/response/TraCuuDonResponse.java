package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.BookingStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/** Kết quả tra cứu đơn (public) — tên, SĐT đã che; không có giấy tờ tùy thân. */
@Data
@Builder
public class TraCuuDonResponse {
    /** PHONG | TOUR */
    private String loaiDon;
    private String bookingCode;
    private BookingStatus status;
    /** Tên hạng phòng hoặc tên tour. */
    private String tenDichVu;
    private LocalDate ngayBatDau;
    private LocalDate ngayKetThuc;
    private LocalTime gioKhoiHanh;
    private Integer soKhach;
    private BigDecimal tongTien;
    private BigDecimal daThanhToan;
    private String contactNameMasked;
    private String contactPhoneMasked;
    /** Còn khi đơn đang chờ thanh toán — để khách quét QR tiếp. */
    private String paymentCode;
    /** Mã vé QR tour (khi đã xác nhận). */
    private String qrTicketCode;
}
