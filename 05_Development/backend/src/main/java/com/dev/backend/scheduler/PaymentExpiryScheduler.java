package com.dev.backend.scheduler;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.payment.PaymentExpirer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** PAY-03: mỗi phút hủy các yêu cầu thanh toán quá thời gian giữ chỗ. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpiryScheduler {

    private final ThanhToanRepository thanhToanRepository;
    private final PaymentExpirer paymentExpirer;
    private final SepayProperties props;

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void huyThanhToanQuaHan() {
        LocalDateTime han = LocalDateTime.now().minusMinutes(props.getHoldMinutes());
        for (ThanhToan tt : thanhToanRepository.findByStatusAndCreatedAtBefore(PaymentStatus.INITIATED, han)) {
            try {
                paymentExpirer.expire(tt.getPaymentCode());
                log.info("Hết hạn thanh toán {} — đã hủy đơn và nhả chỗ", tt.getPaymentCode());
            } catch (Exception e) {
                // Một mã lỗi không chặn các mã còn lại; lần chạy sau thử lại
                log.error("Không hủy được thanh toán quá hạn {}", tt.getPaymentCode(), e);
            }
        }
    }
}
