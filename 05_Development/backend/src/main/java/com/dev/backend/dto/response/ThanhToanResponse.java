package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Thông tin thanh toán SePay (VietQR). Endpoint trạng thái là public (khách không cần tài khoản)
 * nên response KHÔNG chứa thông tin cá nhân (tên, email, SĐT) — paymentCode ngẫu nhiên đóng vai "vé".
 */
@Data
@Builder
public class ThanhToanResponse {
    /** Cũng là nội dung chuyển khoản bắt buộc. */
    private String paymentCode;
    private PaymentScope scope;
    /** INITIATED = đang chờ tiền, SUCCEEDED = đã nhận đủ, FAILED = quá hạn giữ chỗ, CANCELLED = huỷ/tiền đã nộp quầy. */
    private PaymentStatus status;
    private BigDecimal amount;
    /** Mã đơn phòng / tour để hiển thị và tra cứu. */
    private String bookingCode;
    /** Trạng thái đơn đặt phòng/tour liên kết (CONFIRMED, PENDING, CANCELLED...) để client sync state. */
    private String bookingStatus;
    private String bankCode;
    private String accountNumber;
    private String accountHolder;
    private String qrUrl;
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;
    /** Đang bật SEPAY_TEST_AMOUNT (demo): QR thu số tiền nhỏ nhưng đơn vẫn tính là đã trả đủ 100%. */
    private boolean testMode;
}
