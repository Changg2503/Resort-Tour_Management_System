package com.dev.backend.service.payment;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.HoaDonPhienBanService;
import com.dev.backend.service.TourService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Chỗ DUY NHẤT chuyển thanh toán sang SUCCEEDED và xác nhận đơn (PAY-02).
 * Idempotent: SePay gọi lại, khách bấm nút nhiều lần, webhook và nút chạy cùng lúc đều an toàn
 * nhờ khóa dòng thanh_toan + kiểm tra gateway_txn_id.
 * Tách bean riêng để @Transactional có hiệu lực khi gọi từ ThanhToanServiceImpl (tránh self-invocation).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentConfirmer {

    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongService datPhongService;
    private final TourService tourService;
    private final HoaDonPhienBanService hoaDonPhienBanService;
    private final AuditLogService auditLogService;

    @Transactional
    public void confirm(String paymentCode, BigDecimal amountReceived, String gatewayTxnId, String rawJson) {
        if (thanhToanRepository.existsByGatewayTxnId(gatewayTxnId)) {
            log.info("SePay {}: giao dịch đã xử lý trước đó, bỏ qua", gatewayTxnId);
            return;
        }
        ThanhToan tt = thanhToanRepository.lockByPaymentCode(paymentCode).orElse(null);
        if (tt == null) {
            log.warn("SePay {}: mã thanh toán {} không tồn tại", gatewayTxnId, paymentCode);
            return;
        }
        if (tt.getStatus() == PaymentStatus.FAILED) {
            // PAY-05: tiền về sau khi đơn đã hết hạn giữ chỗ — không tự xác nhận, admin xử lý thủ công
            log.error("SePay {}: nhận {} cho mã {} ĐÃ HẾT HẠN — cần liên hệ khách để xử lý thủ công",
                    gatewayTxnId, amountReceived, paymentCode);
            return;
        }
        if (tt.getStatus() == PaymentStatus.CANCELLED) {
            // PAY-07: đơn đã thu tại quầy mà khách vẫn chuyển khoản QR cũ -> thu trùng, admin hoàn tiền thủ công
            log.error("SePay {}: nhận {} cho mã {} ĐÃ HỦY (đơn đã thu tại quầy) — thu trùng, cần hoàn tiền thủ công",
                    gatewayTxnId, amountReceived, paymentCode);
            return;
        }
        if (tt.getStatus() != PaymentStatus.INITIATED) {
            return;
        }
        if (amountReceived.compareTo(tt.getAmount()) < 0) {
            // PAY-04: chuyển thiếu — giữ INITIATED, hết hạn sẽ tự hủy
            log.warn("SePay {}: chuyển thiếu {} / {} cho mã {}", gatewayTxnId, amountReceived, tt.getAmount(), paymentCode);
            return;
        }

        tt.setStatus(PaymentStatus.SUCCEEDED);
        tt.setGatewayTxnId(gatewayTxnId);
        tt.setGatewayResponse(rawJson);
        tt.setPaidAt(LocalDateTime.now());
        thanhToanRepository.save(tt);

        // Xác nhận đơn trong CÙNG transaction với việc ghi nhận tiền (gửi email xác nhận: tích hợp sau)
        switch (tt.getPaymentScope()) {
            case ROOM_PREPAID -> datPhongService.xacNhanDaThanhToan(tt.getDatPhong().getId(), tt.getAmount());
            case TOUR_DIRECT -> tourService.xacNhanDaThanhToan(tt.getDatTour().getId());
            case FNB_DIRECT -> hoaDonPhienBanService.xacNhanDaThanhToan(tt);
            default -> log.warn("Payment scope {} chưa hỗ trợ xác nhận tự động", tt.getPaymentScope());
        }
        auditLogService.log(AuditAction.PAYMENT_SUCCEEDED, "THANH_TOAN", tt.getId(),
                "scope=" + tt.getPaymentScope() + ", gatewayTxnId=" + gatewayTxnId);
        log.info("SePay {}: đã xác nhận thanh toán {} ({} VND)", gatewayTxnId, paymentCode, tt.getAmount());
    }
}
