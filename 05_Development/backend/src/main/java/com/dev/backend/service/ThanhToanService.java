package com.dev.backend.service;

import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TaoThanhToanRequest;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.dto.response.TraCuuDonResponse;

/** Thanh toán trước 100% qua SePay (VietQR) cho đặt phòng và đặt tour. */
public interface ThanhToanService {

    /** Khách CÓ tài khoản mở lại đơn đang chờ thanh toán — kiểm tra chủ đơn. */
    ThanhToanResponse layHoacTaoThanhToan(TaoThanhToanRequest request);

    /** Public: paymentCode ngẫu nhiên là "vé"; response không chứa thông tin cá nhân. */
    ThanhToanResponse layTrangThai(String paymentCode);

    /** Nút "Tôi đã chuyển khoản": tự hỏi SePay API (dùng được cả khi không có webhook). */
    ThanhToanResponse kiemTraQuaSepay(String paymentCode);

    /**
     * PAY-14: khách bỏ đơn CHƯA thanh toán (public — paymentCode là "vé"): nhả phòng / chỗ tour ngay.
     * Đơn đã thanh toán -> lỗi (không hỗ trợ hủy / hoàn tiền).
     */
    ThanhToanResponse huyDonChuaThanhToan(String paymentCode);

    void xuLyWebhook(SepayWebhookPayload payload, String rawJson);

    /** PAY-10: tra cứu đơn bằng mã đơn + email (khách không có tài khoản). */
    TraCuuDonResponse traCuuDon(TraCuuDonRequest request);
}
