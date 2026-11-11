package com.dev.backend.service.payment;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.TourService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PAY-03 (quá hạn giữ chỗ) và PAY-14 (khách bỏ đơn chưa thanh toán). */
@ExtendWith(MockitoExtension.class)
class PaymentExpirerTest {

    private static final String CODE = "PNABCD2345";

    @Mock
    private ThanhToanRepository thanhToanRepository;
    @Mock
    private DatPhongService datPhongService;
    @Mock
    private TourService tourService;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private PaymentExpirer expirer;

    @Test
    @DisplayName("Hết hạn đơn phòng: thanh toán FAILED, hủy đơn phòng, audit PAYMENT_EXPIRED")
    void hetHanDonPhong_huyDonVaGhiAudit() {
        DatPhong datPhong = new DatPhong();
        datPhong.setId("room-1");
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).paymentScope(PaymentScope.ROOM_PREPAID).datPhong(datPhong).build();
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        expirer.expire(CODE);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(thanhToanRepository).save(payment);
        verify(datPhongService).huyDoQuaHanThanhToan("room-1");
        verifyNoInteractions(tourService);
        verify(auditLogService).logAs(isNull(), isNull(), eq(AuditAction.PAYMENT_EXPIRED), eq("THANH_TOAN"), any(), any());
    }

    @Test
    @DisplayName("Khách bỏ đơn tour: trả true, hủy booking tour, audit PAYMENT_CANCELLED_BY_CUSTOMER")
    void khachBoDonTour_huyBookingTour() {
        DatTour datTour = new DatTour();
        datTour.setId("tour-1");
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).paymentScope(PaymentScope.TOUR_DIRECT).datTour(datTour).build();
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        assertThat(expirer.cancelByCustomer(CODE)).isTrue();

        verify(tourService).huyDoQuaHanThanhToan("tour-1");
        verifyNoInteractions(datPhongService);
        verify(auditLogService).logAs(isNull(), isNull(), eq(AuditAction.PAYMENT_CANCELLED_BY_CUSTOMER), eq("THANH_TOAN"), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"SUCCEEDED", "FAILED", "CANCELLED"})
    @DisplayName("Thanh toán đã kết thúc (tiền vừa về / đã hủy): không hủy đơn, trả false")
    void khongConInitiated_khongHuy(PaymentStatus status) {
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).status(status).build();
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        assertThat(expirer.cancelByCustomer(CODE)).isFalse();

        assertThat(payment.getStatus()).isEqualTo(status);
        verify(thanhToanRepository, never()).save(any());
        verifyNoInteractions(datPhongService, tourService, auditLogService);
    }

    @Test
    @DisplayName("Mã thanh toán không tồn tại: trả false")
    void maKhongTonTai_traFalse() {
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.empty());

        assertThat(expirer.cancelByCustomer(CODE)).isFalse();

        verifyNoInteractions(datPhongService, tourService, auditLogService);
    }
}
