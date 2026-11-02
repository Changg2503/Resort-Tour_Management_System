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
import com.dev.backend.service.HoaDonPhienBanService;
import com.dev.backend.service.TourService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC07/UC16 thanh toán SePay — xác nhận &amp; hết hạn (dùng chung M2, M3, M4)
 * [LAYER] Service (payment) | [ADR] ADR-001
 * [RULE] PAY-02 (chỉ xác nhận khi đủ tiền), PAY-03 (hết hạn tự hủy), PAY-04 (chuyển thiếu), PAY-05 (tiền về sau khi hết hạn), idempotent
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentConfirmerExpirerTest {

    @Mock private ThanhToanRepository thanhToanRepository;
    @Mock private DatPhongService datPhongService;
    @Mock private TourService tourService;
    @Mock private HoaDonPhienBanService hoaDonPhienBanService;
    @Mock private AuditLogService auditLogService;

    private PaymentConfirmer confirmer;
    private PaymentExpirer expirer;
    private ThanhToan tt;

    @BeforeEach
    void setUp() {
        confirmer = new PaymentConfirmer(thanhToanRepository, datPhongService, tourService, hoaDonPhienBanService, auditLogService);
        expirer = new PaymentExpirer(thanhToanRepository, datPhongService, tourService, auditLogService);
        DatPhong dp = new DatPhong();
        dp.setId("dp-1");
        tt = ThanhToan.builder().paymentCode("PNABCD2345").paymentScope(PaymentScope.ROOM_PREPAID).datPhong(dp)
                .amount(new BigDecimal("2160000")).status(PaymentStatus.INITIATED).build();
        tt.setId("tt-1");
        when(thanhToanRepository.lockByPaymentCode("PNABCD2345")).thenReturn(Optional.of(tt));
    }

    @Test
    void xacNhan_duTien_chuyenSucceededVaXacNhanDonPhong() {
        confirmer.confirm("PNABCD2345", new BigDecimal("2160000"), "SEPAY-1", "{}");

        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(tt.getPaidAt()).isNotNull();
        assertThat(tt.getGatewayTxnId()).isEqualTo("SEPAY-1");
        verify(datPhongService).xacNhanDaThanhToan("dp-1", new BigDecimal("2160000"));
        verify(auditLogService).log(eq(AuditAction.PAYMENT_SUCCEEDED), eq("THANH_TOAN"), eq("tt-1"), anyString());
    }

    @Test
    void xacNhan_chuyenThieu_giuNguyenChoThanhToan() {
        confirmer.confirm("PNABCD2345", new BigDecimal("2159999"), "SEPAY-2", "{}");

        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        verify(datPhongService, never()).xacNhanDaThanhToan(anyString(), any());
    }

    @Test
    void xacNhan_giaoDichSePayDaXuLy_boQua() {
        when(thanhToanRepository.existsByGatewayTxnId("SEPAY-1")).thenReturn(true);

        confirmer.confirm("PNABCD2345", new BigDecimal("2160000"), "SEPAY-1", "{}");

        verify(thanhToanRepository, never()).lockByPaymentCode(anyString());
        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.INITIATED);
    }

    @Test
    void xacNhan_tienVeSauKhiDonDaHetHan_khongTuXacNhan() {
        tt.setStatus(PaymentStatus.FAILED);

        confirmer.confirm("PNABCD2345", new BigDecimal("2160000"), "SEPAY-3", "{}");

        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(datPhongService, never()).xacNhanDaThanhToan(anyString(), any());
    }

    @Test
    void xacNhan_maKhongTonTai_boQua() {
        confirmer.confirm("PNKHONGCO1", new BigDecimal("1"), "SEPAY-4", "{}");

        verify(thanhToanRepository, never()).save(any());
    }

    @Test
    void xacNhan_thanhToanTour_goiXacNhanTour() {
        DatTour dt = new DatTour();
        dt.setId("dt-1");
        tt.setPaymentScope(PaymentScope.TOUR_DIRECT);
        tt.setDatPhong(null);
        tt.setDatTour(dt);

        confirmer.confirm("PNABCD2345", new BigDecimal("2160000"), "SEPAY-5", null);

        verify(tourService).xacNhanDaThanhToan("dt-1");
    }

    @Test
    void xacNhan_hoaDonNhaHang_goiXacNhanPhienBan() {
        tt.setPaymentScope(PaymentScope.FNB_DIRECT);
        tt.setDatPhong(null);

        confirmer.confirm("PNABCD2345", new BigDecimal("2160000"), "SEPAY-6", null);

        verify(hoaDonPhienBanService).xacNhanDaThanhToan(tt);
    }

    @Test
    void hetHan_choThanhToan_chuyenFailedVaHuyDon() {
        expirer.expire("PNABCD2345");

        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(datPhongService).huyDoQuaHanThanhToan("dp-1");
        verify(auditLogService).logAs(eq(null), eq(null), eq(AuditAction.PAYMENT_EXPIRED), eq("THANH_TOAN"), eq("tt-1"), anyString());
    }

    @Test
    void hetHan_daThanhToan_khongHuy() {
        tt.setStatus(PaymentStatus.SUCCEEDED);

        assertThat(expirer.cancelByCustomer("PNABCD2345")).isFalse();
        verify(datPhongService, never()).huyDoQuaHanThanhToan(anyString());
        assertThat(tt.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void khachBoDon_choThanhToan_huyVaGhiAuditRieng() {
        assertThat(expirer.cancelByCustomer("PNABCD2345")).isTrue();

        verify(auditLogService).logAs(eq(null), eq(null), eq(AuditAction.PAYMENT_CANCELLED_BY_CUSTOMER), anyString(), anyString(), anyString());
    }
}
