package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Data;

/**
 * UC16 — Lượt lưu trú CHECKED_IN của khách, dùng cho lựa chọn "Charge to Room" (BR16-2).
 */
@Data
@Builder
public class PhongLuuTruResponse {
    private String datPhongId;
    private String bookingCode;
    private String roomNumber;
}
