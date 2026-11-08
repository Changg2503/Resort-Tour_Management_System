package com.dev.backend.service.payment;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.repository.ThanhToanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAY-01/07: tạo yêu cầu thanh toán, dựng thông tin VietQR, tìm mã trong nội dung chuyển khoản. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThanhToanFactoryTest {

    @Mock
    private SepayProperties props;
    @Mock
    private ThanhToanRepository thanhToanRepository;

    @InjectMocks
    private ThanhToanFactory factory;

    @BeforeEach
    void setUp() {
        when(props.getPaymentCodePrefix()).thenReturn("PN");
        when(props.getBankCode()).thenReturn("MBBank");
        when(props.getAccountNumber()).thenReturn("0123456789");
        when(props.getAccountHolder()).thenReturn("PHUC NGUYEN");
        when(props.getHoldMinutes()).thenReturn(8);
        when(thanhToanRepository.save(any(ThanhToan.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("PAY-01: mở lại đơn phòng thì trả đúng mã QR cũ còn hiệu lực, không tạo mã mới")
    void donPhong_daCoMaInitiated_traMaCu() {
        DatPhong datPhong = datPhong("room-1", "5400000");
        ThanhToan existing = ThanhToan.builder().paymentCode("PNOLD12345").build();
        when(thanhToanRepository.findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc("room-1", PaymentStatus.INITIATED))
                .thenReturn(Optional.of(existing));

        assertThat(factory.taoHoacLayChoDatPhong(datPhong)).isSameAs(existing);
        verify(thanhToanRepository, never()).save(any());
    }

    @Test
    @DisplayName("Đơn phòng chưa có mã: tạo mã PN + 8 ký tự dễ đọc, thu 100%, làm tròn VND, chờ chuyển khoản")
    void donPhong_chuaCoMa_taoMoi() {
        DatPhong datPhong = datPhong("room-1", "5400000.50");
        when(thanhToanRepository.findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(anyString(), any())).thenReturn(Optional.empty());

        ThanhToan payment = factory.taoHoacLayChoDatPhong(datPhong);

        // Bỏ O/0/I/1 để khách gõ tay nội dung chuyển khoản không nhầm
        assertThat(payment.getPaymentCode()).matches("PN[A-HJ-NP-Z2-9]{8}");
        assertThat(payment.getPaymentScope()).isEqualTo(PaymentScope.ROOM_PREPAID);
        assertThat(payment.getMethod()).isEqualTo(PaymentMethod.BANK_TRANSFER);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(payment.getAmount()).isEqualByComparingTo("5400001");
        assertThat(payment.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Tour: số tiền = đơn giá × số người")
    void datTour_soTienTheoSoNguoi() {
        DatTour datTour = new DatTour();
        datTour.setId("tour-1");
        datTour.setUnitPrice(new BigDecimal("550000"));
        datTour.setNumParticipants(3);
        when(thanhToanRepository.findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(anyString(), any())).thenReturn(Optional.empty());

        ThanhToan payment = factory.taoHoacLayChoDatTour(datTour);

        assertThat(payment.getAmount()).isEqualByComparingTo("1650000");
        assertThat(payment.getPaymentScope()).isEqualTo(PaymentScope.TOUR_DIRECT);
        assertThat(payment.getDatTour()).isSameAs(datTour);
    }

    @Test
    @DisplayName("Chế độ demo test-amount: QR chỉ thu số tiền thử nghiệm")
    void cheDoDemo_thuSoTienThuNghiem() {
        when(props.isTestMode()).thenReturn(true);
        when(props.getTestAmount()).thenReturn(2000L);

        assertThat(factory.soTienCanThu(new BigDecimal("9000000"))).isEqualByComparingTo("2000");
    }

    @Test
    @DisplayName("Tổng tiền null không gây lỗi: thu 0")
    void tongTienNull_thuKhong() {
        assertThat(factory.soTienCanThu(null)).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("PAY-07: lễ tân thu tại quầy ghi nhận ngay SUCCEEDED, thu đúng 100% kể cả đang bật chế độ demo")
    void thuTaiQuay_ghiNhanNgay() {
        when(props.isTestMode()).thenReturn(true);
        when(props.getTestAmount()).thenReturn(2000L);

        ThanhToan payment = factory.ghiNhanThuTaiQuay(datPhong("room-1", "1000000"), PaymentMethod.CASH);

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getMethod()).isEqualTo(PaymentMethod.CASH);
        assertThat(payment.getAmount()).isEqualByComparingTo("1000000");
        assertThat(payment.getPaidAt()).isNotNull();
    }

    @Test
    @DisplayName("Hóa đơn phiên bàn: QR neo vào KOT đầu tiên, số tiền là tổng cả phiên")
    void phienBan_neoVaoKotDauTien() {
        DonMon kot = new DonMon();

        ThanhToan qr = factory.taoChoPhienBan(kot, new BigDecimal("490000"));
        ThanhToan cash = factory.ghiNhanThuPhienBan(kot, PaymentMethod.CASH, new BigDecimal("490000"));

        assertThat(qr.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(qr.getPaymentScope()).isEqualTo(PaymentScope.FNB_DIRECT);
        assertThat(qr.getDonMon()).isSameAs(kot);
        assertThat(cash.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    @DisplayName("Tìm mã: đọc field code trước, rồi tới nội dung chuyển khoản, không phân biệt hoa thường")
    void timMaTrongNoiDung() {
        assertThat(factory.extractPaymentCode("PNABCD2345", "khac")).isEqualTo("PNABCD2345");
        assertThat(factory.extractPaymentCode(null, "MBVCB.123 pnabcd2345 chuyen tien")).isEqualTo("PNABCD2345");
    }

    @Test
    @DisplayName("Không có mã hợp lệ (sai tiền tố, thiếu ký tự, rỗng): trả null")
    void khongCoMaHopLe_traNull() {
        assertThat(factory.extractPaymentCode("XXABCD2345", "PNABC")).isNull();
        assertThat(factory.extractPaymentCode((String) null, null)).isNull();
    }

    @Test
    @DisplayName("Response: có thông tin ngân hàng, link QR, hạn giữ chỗ = lúc tạo + 8 phút")
    void toResponse_dungThongTinQr() {
        DatPhong datPhong = datPhong("room-1", "1000");
        datPhong.setBookingCode("BK-001");
        datPhong.setStatus(BookingStatus.PENDING);
        LocalDateTime createdAt = LocalDateTime.of(2026, 11, 2, 10, 0);
        ThanhToan payment = ThanhToan.builder().paymentCode("PNABCD2345").datPhong(datPhong)
                .amount(new BigDecimal("1000")).createdAt(createdAt).build();

        ThanhToanResponse response = factory.toResponse(payment);

        assertThat(response.getBookingCode()).isEqualTo("BK-001");
        assertThat(response.getBookingStatus()).isEqualTo("PENDING");
        assertThat(response.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(response.getExpiresAt()).isEqualTo(createdAt.plusMinutes(8));
        assertThat(response.getQrUrl()).startsWith("https://qr.sepay.vn/img")
                .contains("acc=0123456789", "bank=MBBank", "amount=1000", "des=PNABCD2345");
    }

    @Test
    @DisplayName("Đơn đã CONFIRMED mà phiên QR vẫn INITIATED: hiển thị CANCELLED để đóng popup QR cũ")
    void donDaXacNhan_qrCuHienThiCancelled() {
        DatPhong datPhong = datPhong("room-1", "1000");
        datPhong.setStatus(BookingStatus.CONFIRMED);
        ThanhToan payment = ThanhToan.builder().paymentCode("PNABCD2345").datPhong(datPhong).amount(new BigDecimal("1000")).build();

        assertThat(factory.toResponse(payment).getStatus()).isEqualTo(PaymentStatus.CANCELLED);
    }

    private DatPhong datPhong(String id, String total) {
        DatPhong datPhong = new DatPhong();
        datPhong.setId(id);
        datPhong.setEstimatedTotal(new BigDecimal(total));
        return datPhong;
    }
}
