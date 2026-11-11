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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PAY-02/04/05/07: chỗ duy nhất chuyển thanh toán sang SUCCEEDED và xác nhận đơn. */
@ExtendWith(MockitoExtension.class)
class PaymentConfirmerTest {

    private static final String CODE = "PNABCD2345";
    private static final String TXN = "SEPAY-1001";

    @Mock
    private ThanhToanRepository thanhToanRepository;
    @Mock
    private DatPhongService datPhongService;
    @Mock
    private TourService tourService;
    @Mock
    private HoaDonPhienBanService hoaDonPhienBanService;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private PaymentConfirmer confirmer;

    @Test
    @DisplayName("Webhook gửi lại cùng mã giao dịch: bỏ qua, không khóa dòng, không xác nhận lần 2")
    void giaoDichDaXuLy_boQua() {
        when(thanhToanRepository.existsByGatewayTxnId(TXN)).thenReturn(true);

        confirmer.confirm(CODE, new BigDecimal("1000"), TXN, "{}");

        verify(thanhToanRepository, never()).lockByPaymentCode(anyString());
        verifyNoInteractions(datPhongService, tourService, hoaDonPhienBanService, auditLogService);
    }

    @Test
    @DisplayName("Mã thanh toán không tồn tại: không làm gì")
    void maKhongTonTai_boQua() {
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.empty());

        confirmer.confirm(CODE, new BigDecimal("1000"), TXN, "{}");

        verify(thanhToanRepository, never()).save(any());
        verifyNoInteractions(datPhongService, tourService, hoaDonPhienBanService, auditLogService);
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "CANCELLED", "SUCCEEDED"})
    @DisplayName("PAY-05/07: tiền về khi thanh toán không còn INITIATED thì không tự xác nhận đơn")
    void trangThaiKhongPhaiInitiated_khongXacNhan(PaymentStatus status) {
        ThanhToan payment = roomPayment("1000");
        payment.setStatus(status);
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("1000"), TXN, "{}");

        assertThat(payment.getStatus()).isEqualTo(status);
        assertThat(payment.getGatewayTxnId()).isNull();
        verify(thanhToanRepository, never()).save(any());
        verifyNoInteractions(datPhongService);
    }

    @Test
    @DisplayName("PAY-04: chuyển thiếu giữ INITIATED, đơn chưa được xác nhận")
    void chuyenThieu_giuInitiated() {
        ThanhToan payment = roomPayment("1000");
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("999"), TXN, "{}");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(payment.getPaidAt()).isNull();
        verifyNoInteractions(datPhongService, auditLogService);
    }

    @Test
    @DisplayName("Nhận đủ tiền đơn phòng: SUCCEEDED, lưu mã giao dịch + JSON gốc, xác nhận đơn, ghi audit")
    void duTienDonPhong_xacNhanVaGhiAudit() {
        ThanhToan payment = roomPayment("1000");
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("1000"), TXN, "{\"id\":1001}");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getGatewayTxnId()).isEqualTo(TXN);
        assertThat(payment.getGatewayResponse()).isEqualTo("{\"id\":1001}");
        assertThat(payment.getPaidAt()).isNotNull();
        verify(thanhToanRepository).save(payment);
        verify(datPhongService).xacNhanDaThanhToan("room-1", new BigDecimal("1000"));
        verify(auditLogService).log(eq(AuditAction.PAYMENT_SUCCEEDED), eq("THANH_TOAN"), any(), contains(TXN));
    }

    @Test
    @DisplayName("Chuyển dư vẫn xác nhận đơn; số tiền xác nhận là số tiền trên yêu cầu thanh toán")
    void chuyenDu_vanXacNhan() {
        ThanhToan payment = roomPayment("1000");
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("1500"), TXN, null);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(datPhongService).xacNhanDaThanhToan("room-1", new BigDecimal("1000"));
    }

    @Test
    @DisplayName("Thanh toán tour: xác nhận đúng booking tour, không đụng đơn phòng")
    void thanhToanTour_xacNhanBookingTour() {
        DatTour datTour = new DatTour();
        datTour.setId("tour-booking-1");
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).paymentScope(PaymentScope.TOUR_DIRECT)
                .datTour(datTour).amount(new BigDecimal("500")).build();
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("500"), TXN, null);

        verify(tourService).xacNhanDaThanhToan("tour-booking-1");
        verifyNoInteractions(datPhongService, hoaDonPhienBanService);
    }

    @Test
    @DisplayName("Thanh toán hóa đơn nhà hàng: chuyển cho hóa đơn phiên bàn")
    void thanhToanNhaHang_xacNhanHoaDonPhienBan() {
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).paymentScope(PaymentScope.FNB_DIRECT)
                .amount(new BigDecimal("500")).build();
        when(thanhToanRepository.lockByPaymentCode(CODE)).thenReturn(Optional.of(payment));

        confirmer.confirm(CODE, new BigDecimal("500"), TXN, null);

        verify(hoaDonPhienBanService).xacNhanDaThanhToan(payment);
        verifyNoInteractions(datPhongService, tourService);
    }

    private ThanhToan roomPayment(String amount) {
        DatPhong datPhong = new DatPhong();
        datPhong.setId("room-1");
        return ThanhToan.builder()
                .paymentCode(CODE)
                .paymentScope(PaymentScope.ROOM_PREPAID)
                .datPhong(datPhong)
                .amount(new BigDecimal(amount))
                .build();
    }
}
