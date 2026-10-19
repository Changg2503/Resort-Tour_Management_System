package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.DepartureStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Số liệu trang Tổng quan. Mỗi khối chỉ có giá trị khi vai trò hiện tại được xem;
 * khối null bị bỏ khỏi JSON (default-property-inclusion: non_null).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TongQuanResponse {

    private LocalDate ngay;
    private LocalDateTime capNhatLuc;

    /** Lễ tân / Manager / Admin. */
    private PhongTongQuan phong;
    /** UC08 — Lễ tân / Manager / Admin. */
    private LeTanTongQuan leTan;
    /** Manager / Admin. */
    private DoanhThuTongQuan doanhThu;
    /** HDV (chỉ chuyến của mình) / Lễ tân / Manager / Admin. */
    private TourTongQuan tour;
    /** F&B / Manager / Admin. */
    private NhaHangTongQuan nhaHang;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhongTongQuan {
        private long tongPhong;
        /** Phòng đang hoạt động (IN_SERVICE) — mẫu số của tỷ lệ lấp đầy. */
        private long dangHoatDong;
        private long dangCoKhach;
        private long phongTrong;
        private long chuaDon;
        private long ngungHoatDong;
        /** % phòng đang có khách trên số phòng đang hoạt động, làm tròn 1 chữ số thập phân. */
        private double tyLeLapDay;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LeTanTongQuan {
        private List<LuotLuuTru> khachDen;
        private List<LuotLuuTru> khachDi;
        private List<LuotLuuTru> dangLuuTru;
        /** Đơn đặt phòng đang giữ chỗ chờ thanh toán (PENDING). */
        private long donChoThanhToan;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LuotLuuTru {
        private String datPhongId;
        private String bookingCode;
        private String contactName;
        private String contactPhone;
        private LocalDate checkInDate;
        private LocalDate checkOutDate;
        private int soKhach;
        private List<String> soPhong;
        private List<String> hangPhong;
        /** Đã quá ngày trả phòng nhưng chưa check-out. */
        private boolean quaHan;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DoanhThuTongQuan {
        private DoanhThuNgay homNay;
        /** 7 ngày gần nhất, cũ -> mới (ngày cuối là hôm nay). */
        private List<DoanhThuNgay> bayNgay;
        private BigDecimal tongBayNgay;
    }

    /** Tiền đã thu trong ngày theo phạm vi thanh toán (thanh_toan.payment_scope). */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DoanhThuNgay {
        private LocalDate ngay;
        /** ROOM_PREPAID — khách trả trước khi đặt phòng. */
        private BigDecimal datPhong;
        /** FINAL_INVOICE — hóa đơn tổng hợp khi trả phòng (gồm cả F&B / tour ghi vào phòng). */
        private BigDecimal hoaDonTraPhong;
        /** TOUR_DIRECT. */
        private BigDecimal tour;
        /** FNB_DIRECT. */
        private BigDecimal nhaHang;
        private BigDecimal tong;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TourTongQuan {
        private List<ChuyenTour> chuyenHomNay;
        /** Booking tour chờ thanh toán — không trả cho HDV. */
        private Long bookingChoThanhToan;
        /** true khi HDV xem: danh sách chỉ gồm chuyến được phân công cho mình. */
        private boolean chiChuyenCuaToi;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChuyenTour {
        private String lichKhoiHanhId;
        private String tourCode;
        private String tourName;
        private LocalTime departureTime;
        private Integer bookedSeats;
        private Integer capacity;
        private String guideName;
        private DepartureStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NhaHangTongQuan {
        private long donChoXuLy;
        private long donDangLam;
        /** Đặt bàn hôm nay, không tính đơn đã hủy / không đến. */
        private long datBanHomNay;
        private long datBanChoXacNhan;
        private long banDangPhucVu;
    }
}
