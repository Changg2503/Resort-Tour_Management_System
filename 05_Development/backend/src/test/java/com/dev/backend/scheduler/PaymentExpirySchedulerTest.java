package com.dev.backend.scheduler;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.payment.PaymentExpirer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PAY-03: mỗi phút hủy các yêu cầu thanh toán quá thời gian giữ chỗ. */
@ExtendWith(MockitoExtension.class)
class PaymentExpirySchedulerTest {

    @Mock
    private ThanhToanRepository thanhToanRepository;
    @Mock
    private PaymentExpirer paymentExpirer;
    @Mock
    private SepayProperties props;

    @InjectMocks
    private PaymentExpiryScheduler scheduler;

    @Test
    @DisplayName("Chỉ quét thanh toán INITIATED tạo trước mốc hiện tại - thời gian giữ chỗ")
    void quetDungMocHetHan() {
        when(props.getHoldMinutes()).thenReturn(8);
        when(thanhToanRepository.findByStatusAndCreatedAtBefore(eq(PaymentStatus.INITIATED), any())).thenReturn(List.of());

        scheduler.huyThanhToanQuaHan();

        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(thanhToanRepository).findByStatusAndCreatedAtBefore(eq(PaymentStatus.INITIATED), cutoff.capture());
        assertThat(cutoff.getValue()).isCloseTo(LocalDateTime.now().minusMinutes(8), within(5, java.time.temporal.ChronoUnit.SECONDS));
        verifyNoInteractions(paymentExpirer);
    }

    @Test
    @DisplayName("Một mã lỗi không chặn các mã còn lại")
    void motMaLoi_vanXuLyMaKhac() {
        when(props.getHoldMinutes()).thenReturn(8);
        when(thanhToanRepository.findByStatusAndCreatedAtBefore(eq(PaymentStatus.INITIATED), any())).thenReturn(List.of(
                ThanhToan.builder().paymentCode("PNFAILED01").build(),
                ThanhToan.builder().paymentCode("PNOK000002").build()));
        doThrow(new RuntimeException("deadlock")).when(paymentExpirer).expire("PNFAILED01");

        scheduler.huyThanhToanQuaHan();

        verify(paymentExpirer).expire("PNOK000002");
    }
}
