package com.dev.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Kết quả đối chiếu CCCD/Hộ chiếu lúc check-in — chỉ trả số đã che (BR-LEGAL-06). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KiemTraCccdResponse {
    /** Đơn đã có số giấy tờ lưu từ lúc đặt phòng. */
    private boolean daCoSoGiayTo;
    /** true nếu số nhập khớp số đã lưu (hoặc đơn chưa có số). */
    private boolean khop;
    private String soDaLuuMasked;
    private String soMoiMasked;
    private String thongBao;
}
