package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.IdType;
import lombok.Data;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
public class CheckInRequest {
    private String chiTietDatPhongId;

    private String phongId;

    /** Bổ sung danh sách phòng được gán khi đơn hàng có nhiều phòng */
    private List<ChiTietPhongGanDto> danhSachPhongGan = new ArrayList<>();

    /**
     * CCCD/Hộ chiếu của người đặt phòng, chỉ cần gửi khi đơn đặt online chưa có sẵn số này -
     * lễ tân xác minh giấy tờ thật rồi nhập bổ sung tại đây. Lưu mã hóa AES-256-GCM (BR-LEGAL-01).
     */
    @ToString.Exclude   // review s3: không lộ số giấy tờ khi log request (BR-LEGAL-01)
    private String contactIdNumber;

    /** Loại giấy tờ của người đặt (CCCD/PASSPORT) — dùng kiểm tra định dạng contactIdNumber. */
    private IdType contactIdType;

    /**
     * Lễ tân đã xác nhận đổi số giấy tờ của đơn khi số nhập lúc check-in KHÁC số đã lưu lúc đặt phòng.
     * Không xác nhận mà số khác nhau -> 409, đơn giữ nguyên.
     */
    private Boolean xacNhanDoiCccd;

    private List<GuestDeclarationDto> danhSachKhach = new ArrayList<>();
}
