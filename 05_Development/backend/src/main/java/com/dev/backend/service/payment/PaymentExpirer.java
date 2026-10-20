package com.dev.backend.service.payment;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.TourService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hủy yêu cầu thanh toán CHƯA trả tiền và hủy đơn tương ứng, trả lại phòng / chỗ tour:
 * - PAY-03: hệ thống tự hủy khi quá hạn giữ chỗ.
 * - PAY-14: khách chủ động bỏ đơn chưa thanh toán (không liên quan hoàn tiền vì chưa có tiền).
 * Đơn đã thanh toán (SUCCEEDED) không bao giờ đi qua đây — dự án không hỗ trợ hủy / hoàn tiền.
 */
@Component
@RequiredArgsConstructor
public class PaymentExpirer {

    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongService datPhongService;
    private final TourService tourService;
    private final AuditLogService auditLogService;

    /** PAY-03: job hết hạn. */
    @Transactional
    public void expire(String paymentCode) {
        cancelUnpaid(paymentCode, AuditAction.PAYMENT_EXPIRED);
    }

    /** PAY-14: khách bỏ đơn chưa thanh toán. Trả false nếu đơn không còn ở trạng thái chờ thanh toán. */
    @Transactional
    public boolean cancelByCustomer(String paymentCode) {
        return cancelUnpaid(paymentCode, AuditAction.PAYMENT_CANCELLED_BY_CUSTOMER);
    }

    private boolean cancelUnpaid(String paymentCode, AuditAction action) {
        // Khóa cùng dòng với PaymentConfirmer: tiền vừa về / webhook vừa xác nhận thì ở đây thấy SUCCEEDED và dừng
        ThanhToan tt = thanhToanRepository.lockByPaymentCode(paymentCode).orElse(null);
        if (tt == null || tt.getStatus() != PaymentStatus.INITIATED) return false;

        tt.setStatus(PaymentStatus.FAILED);
        thanhToanRepository.save(tt);
        if (tt.getDatPhong() != null) datPhongService.huyDoQuaHanThanhToan(tt.getDatPhong().getId());
        if (tt.getDatTour() != null) tourService.huyDoQuaHanThanhToan(tt.getDatTour().getId());
        auditLogService.logAs(null, null, action, "THANH_TOAN", tt.getId(), "scope=" + tt.getPaymentScope());
        return true;
    }
}
