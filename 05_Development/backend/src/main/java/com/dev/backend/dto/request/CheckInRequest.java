package com.dev.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

@Data
public class CheckInRequest {
    @NotBlank(message = "ID chi tiết đặt phòng không được để trống")
    private String chiTietDatPhongId;

    @NotBlank(message = "Số phòng được gán không được để trống")
    private String phongId;

    /**
     * CCCD/Hộ chiếu của người đặt phòng, chỉ cần gửi khi đơn đặt online chưa có sẵn số này -
     * lễ tân xác minh giấy tờ thật rồi nhập bổ sung tại đây. Lưu mã hóa AES-256-GCM (BR-LEGAL-01).
     */
    @ToString.Exclude   // review s3: không lộ số giấy tờ khi log request (BR-LEGAL-01)
    private String contactIdNumber;

    private List<GuestDeclarationDto> danhSachKhach = new ArrayList<>();
}
