package com.dev.backend.service.impl;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TaoThanhToanRequest;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.SepayTransactionListResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.dto.response.TraCuuDonResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.payment.PaymentConfirmer;
import com.dev.backend.service.payment.PaymentExpirer;
import com.dev.backend.service.payment.SepayApiClient;
import com.dev.backend.service.payment.ThanhToanFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Webhook / kiểm tra SePay, bỏ đơn, tra cứu đơn (PAY-02/06/10/14) và chống IDOR khi lấy QR. */
@ExtendWith(MockitoExtension.class)
class ThanhToanServiceImplTest {

    private static final String CODE = "PNABCD2345";

    @Mock
    private ThanhToanRepository thanhToanRepository;
    @Mock
    private DatPhongRepository datPhongRepository;
    @Mock
    private DatTourRepository datTourRepository;
    @Mock
    private ThanhToanFactory thanhToanFactory;
    @Mock
    private PaymentConfirmer paymentConfirmer;
    @Mock
    private PaymentExpirer paymentExpirer;
    @Mock
    private SepayApiClient sepayApiClient;
    @Mock
    private SepayProperties sepayProperties;
    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private ThanhToanServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /* ============================== Webhook SePay ============================== */

    @Test
    @DisplayName("Webhook tiền ra (out): bỏ qua")
    void webhook_tienRa_boQua() {
        service.xuLyWebhook(webhook(1L, "out", 1000L, CODE), "{}");
        verifyNoInteractions(paymentConfirmer, thanhToanFactory);
    }

    @Test
    @DisplayName("Webhook thiếu id hoặc số tiền: bỏ qua")
    void webhook_thieuTruong_boQua() {
        service.xuLyWebhook(webhook(null, "in", 1000L, CODE), "{}");
        service.xuLyWebhook(webhook(1L, "in", null, CODE), "{}");
        verifyNoInteractions(paymentConfirmer);
    }

    @Test
    @DisplayName("Webhook không tìm thấy mã thanh toán trong nội dung: không xác nhận gì")
    void webhook_khongCoMa_boQua() {
        when(thanhToanFactory.extractPaymentCode(any(), any())).thenReturn(null);
        service.xuLyWebhook(webhook(1L, "in", 1000L, "chuyen tien"), "{}");
        verifyNoInteractions(paymentConfirmer);
    }

    @Test
    @DisplayName("Webhook hợp lệ: gọi xác nhận với mã giao dịch SEPAY-{id} và JSON gốc để đối soát")
    void webhook_hopLe_xacNhan() {
        when(thanhToanFactory.extractPaymentCode(any(), any())).thenReturn(CODE);

        service.xuLyWebhook(webhook(77L, "IN", 1000L, CODE), "{\"id\":77}");

        verify(paymentConfirmer).confirm(CODE, BigDecimal.valueOf(1000L), "SEPAY-77", "{\"id\":77}");
    }

    /* ============================ "Tôi đã chuyển khoản" ============================ */

    @Test
    @DisplayName("Kiểm tra qua SePay API: mã chuẩn hóa hoa/thường, gặp giao dịch khớp thì xác nhận với số tiền thực nhận")
    void kiemTra_coGiaoDichKhop_xacNhan() {
        givenPayment(PaymentStatus.INITIATED);
        when(sepayApiClient.layGiaoDichGanDay()).thenReturn(List.of(
                new SepayTransactionListResponse.Transaction("9", "khac", "1000.00", null),
                new SepayTransactionListResponse.Transaction("10", CODE, "2500.00", CODE)));
        when(thanhToanFactory.extractPaymentCode(null, "khac")).thenReturn(null);
        when(thanhToanFactory.extractPaymentCode(CODE, CODE)).thenReturn(CODE);
        givenStatusLookup(PaymentStatus.SUCCEEDED);

        ThanhToanResponse result = service.kiemTraQuaSepay(" pnabcd2345 ");

        assertThat(result.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(paymentConfirmer).confirm(CODE, new BigDecimal("2500.00"), "SEPAY-10", null);
    }

    @Test
    @DisplayName("Giao dịch có số tiền 0 hoặc không đọc được số: không xác nhận")
    void kiemTra_soTienKhongHopLe_khongXacNhan() {
        givenPayment(PaymentStatus.INITIATED);
        when(sepayApiClient.layGiaoDichGanDay()).thenReturn(List.of(
                new SepayTransactionListResponse.Transaction("1", CODE, "abc", CODE),
                new SepayTransactionListResponse.Transaction("2", CODE, "0", CODE),
                new SepayTransactionListResponse.Transaction("3", CODE, null, CODE)));
        givenStatusLookup(PaymentStatus.INITIATED);

        service.kiemTraQuaSepay(CODE);

        verify(paymentConfirmer, never()).confirm(anyString(), any(), anyString(), any());
    }

    @Test
    @DisplayName("Thanh toán đã xong: không gọi SePay API nữa")
    void kiemTra_daThanhToan_khongGoiSepay() {
        givenPayment(PaymentStatus.SUCCEEDED);
        givenStatusLookup(PaymentStatus.SUCCEEDED);

        service.kiemTraQuaSepay(CODE);

        verifyNoInteractions(sepayApiClient, paymentConfirmer);
    }

    @Test
    @DisplayName("Chế độ mock dev: coi như nhận đủ tiền, vẫn đi qua PaymentConfirmer, không gọi SePay")
    void kiemTra_cheDoMock_xacNhanQuaConfirmer() {
        ThanhToan payment = givenPayment(PaymentStatus.INITIATED);
        payment.setAmount(new BigDecimal("1000"));
        when(sepayProperties.isMockSuccess()).thenReturn(true);
        givenStatusLookup(PaymentStatus.SUCCEEDED);

        service.kiemTraQuaSepay(CODE);

        verify(paymentConfirmer).confirm(CODE, new BigDecimal("1000"), "MOCK-" + CODE, null);
        verifyNoInteractions(sepayApiClient);
    }

    @Test
    @DisplayName("Mã không tồn tại: 404")
    void kiemTra_maKhongTonTai_404() {
        when(thanhToanRepository.findByPaymentCode(CODE)).thenReturn(Optional.empty());

        assertHttpStatus(() -> service.kiemTraQuaSepay(CODE), HttpStatus.NOT_FOUND);
    }

    /* ============================== Bỏ đơn (PAY-14) ============================== */

    @Test
    @DisplayName("Đơn đã thanh toán: không cho bỏ đơn (409), không hủy")
    void boDon_daThanhToan_409() {
        givenPayment(PaymentStatus.SUCCEEDED);

        assertHttpStatus(() -> service.huyDonChuaThanhToan(CODE), HttpStatus.CONFLICT);
        verifyNoInteractions(paymentExpirer);
    }

    @Test
    @DisplayName("Bỏ đơn thành công: trả trạng thái mới nhất")
    void boDon_thanhCong() {
        givenPayment(PaymentStatus.INITIATED);
        when(paymentExpirer.cancelByCustomer(CODE)).thenReturn(true);
        givenStatusLookup(PaymentStatus.FAILED);

        assertThat(service.huyDonChuaThanhToan(CODE).getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    @DisplayName("Tiền vừa về đúng lúc bấm bỏ đơn: báo 409, đơn không bị hủy")
    void boDon_tienVuaVe_409() {
        givenPayment(PaymentStatus.INITIATED);
        when(paymentExpirer.cancelByCustomer(CODE)).thenReturn(false);
        givenStatusLookup(PaymentStatus.SUCCEEDED);

        assertHttpStatus(() -> service.huyDonChuaThanhToan(CODE), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Đơn đã hết hạn / đã bỏ trước đó: trả trạng thái hiện tại, không lỗi")
    void boDon_daHetHan_traTrangThai() {
        givenPayment(PaymentStatus.FAILED);
        when(paymentExpirer.cancelByCustomer(CODE)).thenReturn(false);
        givenStatusLookup(PaymentStatus.FAILED);

        assertThat(service.huyDonChuaThanhToan(CODE).getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    /* =============================== Tra cứu đơn (PAY-10) =============================== */

    @Test
    @DisplayName("Tra cứu đúng mã + email: che bớt họ tên, SĐT; đơn chờ thanh toán có mã QR; ghi audit")
    void traCuu_dungEmail_cheThongTin() {
        DatPhong datPhong = bookingForLookup("BK-001", "khach@example.com", BookingStatus.PENDING);
        when(datPhongRepository.findByBookingCode("BK-001")).thenReturn(Optional.of(datPhong));
        when(thanhToanRepository.findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc("room-1", PaymentStatus.INITIATED))
                .thenReturn(Optional.of(ThanhToan.builder().paymentCode(CODE).build()));

        TraCuuDonResponse result = service.traCuuDon(new TraCuuDonRequest(" bk-001 ", " KHACH@example.com "));

        assertThat(result.getLoaiDon()).isEqualTo("PHONG");
        assertThat(result.getPaymentCode()).isEqualTo(CODE);
        assertThat(result.getContactNameMasked()).isEqualTo("N***** G** H**");
        assertThat(result.getContactPhoneMasked()).isEqualTo("09******01");
        verify(auditLogService).logAs(isNull(), isNull(), any(), eq("PHONG"), eq("BK-001"), any());
    }

    @Test
    @DisplayName("Đơn không còn chờ thanh toán: không trả mã QR")
    void traCuu_donDaXacNhan_khongCoMaQr() {
        DatPhong datPhong = bookingForLookup("BK-001", "khach@example.com", BookingStatus.CONFIRMED);
        when(datPhongRepository.findByBookingCode("BK-001")).thenReturn(Optional.of(datPhong));

        assertThat(service.traCuuDon(new TraCuuDonRequest("BK-001", "khach@example.com")).getPaymentCode()).isNull();
    }

    @Test
    @DisplayName("Sai email hay sai mã đều 404 với cùng một thông báo (không lộ mã đơn nào tồn tại)")
    void traCuu_saiEmailHoacSaiMa_cungThongBao() {
        when(datPhongRepository.findByBookingCode("BK-001"))
                .thenReturn(Optional.of(bookingForLookup("BK-001", "khach@example.com", BookingStatus.PENDING)));
        when(datTourRepository.findByBookingCode(anyString())).thenReturn(Optional.empty());
        when(datPhongRepository.findByBookingCode("BK-XXX")).thenReturn(Optional.empty());

        CommonException wrongEmail = catchCommon(() -> service.traCuuDon(new TraCuuDonRequest("BK-001", "khac@example.com")));
        CommonException wrongCode = catchCommon(() -> service.traCuuDon(new TraCuuDonRequest("BK-XXX", "khach@example.com")));

        assertThat(wrongEmail.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(wrongCode.getMessage()).isEqualTo(wrongEmail.getMessage());
    }

    @Test
    @DisplayName("Che thông tin với dữ liệu biên: rỗng / quá ngắn trả null")
    void cheThongTin_duLieuBien() {
        assertThat(ThanhToanServiceImpl.maskName(null)).isNull();
        assertThat(ThanhToanServiceImpl.maskName("  ")).isNull();
        assertThat(ThanhToanServiceImpl.maskName("A")).isEqualTo("A*");
        assertThat(ThanhToanServiceImpl.maskPhone("0912")).isNull();
        assertThat(ThanhToanServiceImpl.maskPhone(null)).isNull();
    }

    /* =========================== Lấy QR thanh toán (chống IDOR) =========================== */

    @Test
    @DisplayName("Không phải chủ đơn cũng không phải nhân viên: 403")
    void layQr_khongPhaiChuDon_403() {
        DatPhong datPhong = new DatPhong();
        datPhong.setStatus(BookingStatus.PENDING);
        datPhong.setNguoiDung(user("chu-don"));
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));
        login("nguoi-khac", "GUEST");

        assertHttpStatus(() -> service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_PHONG, "room-1")), HttpStatus.FORBIDDEN);
        verifyNoInteractions(thanhToanFactory);
    }

    @Test
    @DisplayName("Đơn của khách vãng lai không có tài khoản: chưa đăng nhập không mở lại được bằng id đơn")
    void layQr_chuaDangNhap_403() {
        DatPhong datPhong = new DatPhong();
        datPhong.setStatus(BookingStatus.PENDING);
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));

        assertHttpStatus(() -> service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_PHONG, "room-1")), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Lễ tân mở lại QR cho đơn của khách: được phép")
    void layQr_leTan_duocPhep() {
        DatPhong datPhong = new DatPhong();
        datPhong.setStatus(BookingStatus.PENDING);
        datPhong.setNguoiDung(user("chu-don"));
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).build();
        ThanhToanResponse response = ThanhToanResponse.builder().paymentCode(CODE).build();
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));
        when(thanhToanFactory.taoHoacLayChoDatPhong(datPhong)).thenReturn(payment);
        when(thanhToanFactory.toResponse(payment)).thenReturn(response);
        login("le-tan", "RECEPTIONIST");

        assertThat(service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_PHONG, "room-1"))).isSameAs(response);
    }

    @Test
    @DisplayName("Đơn không ở trạng thái chờ thanh toán: 400")
    void layQr_khongChoThanhToan_400() {
        DatPhong datPhong = new DatPhong();
        datPhong.setStatus(BookingStatus.CONFIRMED);
        datPhong.setNguoiDung(user("chu-don"));
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));
        login("chu-don", "GUEST");

        assertHttpStatus(() -> service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_PHONG, "room-1")), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("PAY-06: tour ghi vào hóa đơn phòng không tạo QR, thanh toán khi trả phòng")
    void layQr_tourGhiVaoPhong_400() {
        DatTour datTour = new DatTour();
        datTour.setStatus(BookingStatus.PENDING);
        datTour.setChargeToRoom(true);
        datTour.setNguoiDung(user("chu-don"));
        when(datTourRepository.findById("tour-1")).thenReturn(Optional.of(datTour));
        login("chu-don", "GUEST");

        assertHttpStatus(() -> service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_TOUR, "tour-1")), HttpStatus.BAD_REQUEST);
        verifyNoInteractions(thanhToanFactory);
    }

    @Test
    @DisplayName("Đơn không tồn tại: 404")
    void layQr_khongTonTai_404() {
        when(datPhongRepository.findById("x")).thenReturn(Optional.empty());

        assertHttpStatus(() -> service.layHoacTaoThanhToan(request(TaoThanhToanRequest.LoaiThanhToan.DAT_PHONG, "x")), HttpStatus.NOT_FOUND);
    }

    /* ================================== Helpers ================================== */

    private ThanhToan givenPayment(PaymentStatus status) {
        ThanhToan payment = ThanhToan.builder().paymentCode(CODE).status(status).build();
        when(thanhToanRepository.findByPaymentCode(CODE)).thenReturn(Optional.of(payment));
        return payment;
    }

    private void givenStatusLookup(PaymentStatus status) {
        when(thanhToanFactory.timTheoMa(CODE))
                .thenReturn(Optional.of(ThanhToanResponse.builder().paymentCode(CODE).status(status).build()));
    }

    private SepayWebhookPayload webhook(Long id, String transferType, Long amount, String content) {
        SepayWebhookPayload payload = new SepayWebhookPayload();
        payload.setId(id);
        payload.setTransferType(transferType);
        payload.setTransferAmount(amount);
        payload.setContent(content);
        return payload;
    }

    private DatPhong bookingForLookup(String code, String email, BookingStatus status) {
        DatPhong datPhong = new DatPhong();
        datPhong.setId("room-1");
        datPhong.setBookingCode(code);
        datPhong.setContactEmail(email);
        datPhong.setContactName("Nguyễn Gia Hân");
        datPhong.setContactPhone("0912000001");
        datPhong.setStatus(status);
        datPhong.setNumAdults(2);
        return datPhong;
    }

    private TaoThanhToanRequest request(TaoThanhToanRequest.LoaiThanhToan loai, String id) {
        TaoThanhToanRequest request = new TaoThanhToanRequest();
        request.setLoai(loai);
        request.setDoiTuongId(id);
        return request;
    }

    private NguoiDung user(String id) {
        NguoiDung nguoiDung = new NguoiDung();
        nguoiDung.setId(id);
        return nguoiDung;
    }

    private void login(String userId, String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        CustomUserDetails principal = new CustomUserDetails(userId, userId + "@example.com", "x", UserStatus.ACTIVE, authorities, false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void assertHttpStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOf(CommonException.class).hasFieldOrPropertyWithValue("httpStatus", status);
    }

    private CommonException catchCommon(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        return (CommonException) org.assertj.core.api.Assertions.catchThrowable(call);
    }
}
