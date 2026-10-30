package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.TrangThaiKhaiBao;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Khai báo lưu trú gom theo đơn đặt phòng, trong đơn gom theo phòng. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KhaiBaoLuuTruNhomResponse {
    private String datPhongId;
    private String bookingCode;
    private String contactName;
    private BookingStatus bookingStatus;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private int soKhach;
    private int soChuaKhaiBao;
    /** Hạn sớm nhất trong các khách chưa khai báo (null nếu đã khai báo hết). */
    private LocalDateTime hanKhaiBao;
    /** QUA_HAN nếu có khách quá hạn, CHUA_KHAI_BAO nếu còn khách chưa gửi, ngược lại DA_KHAI_BAO. */
    private TrangThaiKhaiBao trangThai;
    private List<PhongKhaiBao> phong;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PhongKhaiBao {
        private String chiTietDatPhongId;
        private String roomNumber;
        private String hangPhongName;
        private List<KhaiBaoLuuTruResponse> khach;
    }
}
