package com.dev.backend.integration;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TraCuuDonRequest;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.dto.response.TraCuuDonResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.HangPhongNgayId;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.entity.TonKhoPhong;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.HangPhongRepository;
import com.dev.backend.repository.PhongRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.repository.TonKhoPhongRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.ThanhToanService;
import com.dev.backend.service.payment.PaymentExpirer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Luồng tiền qua các tầng thật trên MySQL: webhook SePay -> xác nhận đơn -> Folio -> quyết toán -> check-out.
 * Mỗi test @Transactional rollback nên không để lại dữ liệu. Gọi flushAndClear() giữa các lần gọi service để mỗi
 * lần gọi có persistence context mới, giống các transaction tách biệt ngoài production.
 */
@Transactional
class FolioPaymentIntegrationTest extends AbstractMysqlIntegrationTest {

    private final LocalDate checkIn = LocalDate.now().plusDays(10);
    private final LocalDate checkOut = checkIn.plusDays(1);

    @Autowired
    private DatPhongService datPhongService;
    @Autowired
    private FolioService folioService;
    @Autowired
    private ThanhToanService thanhToanService;
    @Autowired
    private PaymentExpirer paymentExpirer;
    @Autowired
    private DatPhongRepository datPhongRepository;
    @Autowired
    private HangPhongRepository hangPhongRepository;
    @Autowired
    private PhongRepository phongRepository;
    @Autowired
    private ThanhToanRepository thanhToanRepository;
    @Autowired
    private TonKhoPhongRepository tonKhoPhongRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private HangPhong hangPhong;
    private String contactEmail;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        contactEmail = "folio." + suffix.toLowerCase() + "@example.com";
        hangPhong = hangPhongRepository.saveAndFlush(HangPhong.builder()
                .code("F" + suffix)
                .name("Folio test " + suffix)
                .basePrice(new BigDecimal("1000000"))
                .build());
        phongRepository.saveAndFlush(Phong.builder()
                .hangPhong(hangPhong).roomNumber(suffix + "1").floorNo(9).serviceStatus(ServiceStatus.IN_SERVICE).build());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /* ========================== Webhook SePay -> xác nhận đơn ========================== */

    @Test
    @DisplayName("PAY-01/02: đặt phòng online -> webhook đủ tiền -> đơn CONFIRMED, thanh toán SUCCEEDED, ghi nhận đã trả 100%")
    void webhookDuTien_xacNhanDon() {
        DatPhongResponse booking = onlineBooking();
        ThanhToanResponse payment = booking.getPayment();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.INITIATED);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
        flushAndClear();

        thanhToanService.xuLyWebhook(webhook(101L, payment.getPaymentCode(), payment.getAmount().longValue()), "{\"id\":101}");
        flushAndClear();

        DatPhong saved = datPhongRepository.findById(booking.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(saved.getDepositAmount()).isEqualByComparingTo(saved.getEstimatedTotal());
        ThanhToan paid = thanhToanRepository.findByPaymentCode(payment.getPaymentCode()).orElseThrow();
        assertThat(paid.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(paid.getGatewayTxnId()).isEqualTo("SEPAY-101");
        assertThat(paid.getGatewayResponse()).contains("101");
        assertThat(paid.getPaidAt()).isNotNull();
    }

    @Test
    @DisplayName("Webhook gửi lại cùng giao dịch: an toàn, không xử lý lần 2")
    void webhookGuiLai_idempotent() {
        DatPhongResponse booking = onlineBooking();
        ThanhToanResponse payment = booking.getPayment();
        SepayWebhookPayload payload = webhook(102L, payment.getPaymentCode(), payment.getAmount().longValue());

        // gateway_response là cột JSON
        thanhToanService.xuLyWebhook(payload, "{\"lan\":1}");
        flushAndClear();
        thanhToanService.xuLyWebhook(payload, "{\"lan\":2}");
        flushAndClear();

        assertThat(thanhToanRepository.findByPaymentCode(payment.getPaymentCode()).orElseThrow().getGatewayResponse()).contains("lan").doesNotContain("2");
    }

    @Test
    @DisplayName("PAY-04: chuyển thiếu: đơn vẫn PENDING, thanh toán vẫn INITIATED")
    void webhookThieuTien_giuPending() {
        DatPhongResponse booking = onlineBooking();
        ThanhToanResponse payment = booking.getPayment();

        thanhToanService.xuLyWebhook(webhook(103L, payment.getPaymentCode(), payment.getAmount().longValue() - 1), "{}");
        flushAndClear();

        assertThat(datPhongRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(thanhToanRepository.findByPaymentCode(payment.getPaymentCode()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.INITIATED);
    }

    @Test
    @DisplayName("PAY-03/05: quá hạn giữ chỗ -> đơn CANCELLED, trả tồn kho; tiền về muộn không hồi sinh đơn")
    void hetHan_traTonKho_tienVeMuonKhongXacNhan() {
        DatPhongResponse booking = onlineBooking();
        ThanhToanResponse payment = booking.getPayment();
        flushAndClear();
        assertThat(sold(checkIn)).isEqualTo(1);

        paymentExpirer.expire(payment.getPaymentCode());
        flushAndClear();

        assertThat(datPhongRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(sold(checkIn)).isZero();
        assertThat(thanhToanRepository.findByPaymentCode(payment.getPaymentCode()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.FAILED);

        thanhToanService.xuLyWebhook(webhook(104L, payment.getPaymentCode(), payment.getAmount().longValue()), "{}");
        flushAndClear();

        assertThat(datPhongRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    @DisplayName("PAY-14: khách bỏ đơn chưa thanh toán -> hủy đơn, trả tồn kho; đơn đã thanh toán thì 409")
    void boDon() {
        DatPhongResponse unpaid = onlineBooking();
        flushAndClear();
        assertThat(thanhToanService.huyDonChuaThanhToan(unpaid.getPayment().getPaymentCode()).getBookingStatus()).isEqualTo("CANCELLED");
        flushAndClear();
        assertThat(sold(checkIn)).isZero();

        DatPhongResponse paid = onlineBooking();
        ThanhToanResponse payment = paid.getPayment();
        thanhToanService.xuLyWebhook(webhook(105L, payment.getPaymentCode(), payment.getAmount().longValue()), "{}");
        flushAndClear();
        assertThatThrownBy(() -> thanhToanService.huyDonChuaThanhToan(payment.getPaymentCode()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("PAY-10: tra cứu đơn: đúng email thấy mã QR và thông tin đã che; sai email 404")
    void traCuuDon() {
        DatPhongResponse booking = onlineBooking();
        flushAndClear();

        TraCuuDonResponse result = thanhToanService.traCuuDon(new TraCuuDonRequest(booking.getBookingCode(), contactEmail.toUpperCase()));
        assertThat(result.getPaymentCode()).isEqualTo(booking.getPayment().getPaymentCode());
        assertThat(result.getContactPhoneMasked()).isEqualTo("09******78");
        assertThat(result.getContactNameMasked()).doesNotContain("Khach Folio");

        assertThatThrownBy(() -> thanhToanService.traCuuDon(new TraCuuDonRequest(booking.getBookingCode(), "khac@example.com")))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.NOT_FOUND);
    }

    /* ============================ Folio trên dữ liệu thật ============================ */

    @Test
    @DisplayName("Đơn đã trả 100% qua SePay, mở Folio: tiền phòng DEBIT, tiền đã trả CREDIT, dư nợ 0")
    void folio_donDaTraDu_duNoBangKhong() {
        DatPhongResponse booking = onlineBooking();
        ThanhToanResponse payment = booking.getPayment();
        thanhToanService.xuLyWebhook(webhook(106L, payment.getPaymentCode(), payment.getAmount().longValue()), "{}");
        flushAndClear();

        FolioResponse folio = reload(openFolio(booking.getId()));

        assertThat(folio.getTotalDebit()).isEqualByComparingTo(booking.getEstimatedTotal());
        assertThat(folio.getTotalCredit()).isEqualByComparingTo(booking.getEstimatedTotal());
        assertThat(folio.getBalance()).isEqualByComparingTo("0");
        assertThat(folio.getFolioNumber()).startsWith("FO-").hasSizeLessThanOrEqualTo(20);
        assertThat(folio.getStatus()).isEqualTo(OpenClosedStatus.OPEN);
    }

    @Test
    @DisplayName("Mở Folio: response trả ngay phải có đúng tiền phòng, không chờ lần đọc sau")
    void folio_moMoi_responseCoTienPhong() {
        DatPhong datPhong = checkedInBooking();
        flushAndClear();

        FolioResponse folio = folioService.autoCreateFolioForCheckedInBooking(datPhongRepository.findById(datPhong.getId()).orElseThrow());

        assertThat(folio.getBalance()).isEqualByComparingTo(datPhong.getEstimatedTotal());
    }

    @Test
    @DisplayName("Mở Folio 2 lần cho một đơn: không tạo thêm, không ghi nợ trùng tiền phòng")
    void folio_moHaiLan_khongTrung() {
        DatPhong datPhong = checkedInBooking();
        String first = openFolio(datPhong.getId());
        flushAndClear();

        String second = openFolio(datPhong.getId());
        flushAndClear();

        assertThat(second).isEqualTo(first);
        assertThat(folioService.layChiTietFolio(first).getTransactions()).hasSize(1);
    }

    @Test
    @DisplayName("Ghi nợ dịch vụ: dư nợ tăng ngay trong response, cột sinh signed_amount đúng dấu")
    void folio_ghiNo_tangDuNo() {
        DatPhong datPhong = checkedInBooking();
        String folioId = openFolio(datPhong.getId());
        flushAndClear();

        FolioResponse updated = folioService.ghiNoFolio(folioId, charge(TransactionType.FNB, Direction.DEBIT, "250000"), null);

        assertThat(updated.getBalance()).isEqualByComparingTo(datPhong.getEstimatedTotal().add(new BigDecimal("250000")));
        flushAndClear();
        folioService.ghiNoFolio(folioId, charge(TransactionType.PAYMENT, Direction.CREDIT, "100000"), null);
        flushAndClear();
        assertThat(signedAmounts(folioId)).extracting(BigDecimal::signum).contains(1, -1);
        assertThat(reload(folioId).getBalance())
                .isEqualByComparingTo(datPhong.getEstimatedTotal().add(new BigDecimal("150000")));
    }

    @Test
    @DisplayName("Quyết toán: dữ liệu trong DB: thêm CREDIT đúng số dư, dư nợ 0, Folio CLOSED")
    void folio_quyetToan_duLieuDb() {
        DatPhong datPhong = checkedInBooking();
        String folioId = openFolio(datPhong.getId());
        flushAndClear();

        folioService.thanhToanQuyetToanFolio(folioId, null);
        flushAndClear();

        FolioResponse folio = reload(folioId);
        assertThat(folio.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
        assertThat(folio.getClosedAt()).isNotNull();
        assertThat(folio.getBalance()).isEqualByComparingTo("0");
        assertThat(folio.getTotalCredit()).isEqualByComparingTo(datPhong.getEstimatedTotal());
    }

    @Test
    @DisplayName("Quyết toán: response trả về cho giao diện phải báo dư nợ 0")
    void folio_quyetToan_responseBaoDuNoBangKhong() {
        DatPhong datPhong = checkedInBooking();
        String folioId = openFolio(datPhong.getId());
        flushAndClear();

        FolioResponse settled = folioService.thanhToanQuyetToanFolio(folioId, null);

        assertThat(settled.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
        assertThat(settled.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Folio đã đóng: không ghi nợ thêm, không quyết toán lại")
    void folio_daDong_chanThaoTac() {
        String folioId = openFolio(checkedInBooking().getId());
        flushAndClear();
        folioService.thanhToanQuyetToanFolio(folioId, null);
        flushAndClear();

        assertThatThrownBy(() -> folioService.ghiNoFolio(folioId, charge(TransactionType.FNB, Direction.DEBIT, "1000"), null))
                .isInstanceOf(CommonException.class);
        assertThatThrownBy(() -> folioService.thanhToanQuyetToanFolio(folioId, null))
                .isInstanceOf(CommonException.class);
    }

    @Test
    @DisplayName("Folio append-only: trigger DB chặn sửa giao dịch")
    void folio_triggerChanUpdate() {
        String folioId = openFolio(checkedInBooking().getId());
        flushAndClear();

        assertThatThrownBy(() -> entityManager.createNativeQuery(
                        "update giao_dich_so_khach set amount = 1 where so_khach_id = :id")
                .setParameter("id", folioId).executeUpdate())
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("Folio append-only: trigger DB chặn xóa giao dịch")
    void folio_triggerChanDelete() {
        String folioId = openFolio(checkedInBooking().getId());
        flushAndClear();

        assertThatThrownBy(() -> entityManager.createNativeQuery(
                        "delete from giao_dich_so_khach where so_khach_id = :id")
                .setParameter("id", folioId).executeUpdate())
                .isInstanceOf(Exception.class);
    }

    /* ============================== BR-BIZ-19: check-out ============================== */

    @Test
    @DisplayName("BR-BIZ-19: Folio còn nợ: chặn check-out, trạng thái vẫn CHECKED_IN")
    void checkOut_conNo_biChan() {
        DatPhong datPhong = checkedInBooking();
        openFolio(datPhong.getId());
        flushAndClear();
        loginAs("RECEPTIONIST");

        assertThatThrownBy(() -> datPhongService.checkOutLuuTru(datPhong.getId()))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("dư nợ");
        flushAndClear();
        assertThat(datPhongRepository.findById(datPhong.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    }

    @Test
    @DisplayName("BR-BIZ-19: đơn CHECKED_IN còn nợ nhưng chưa có sổ Folio: check-out vẫn phải bị chặn")
    void checkOut_chuaCoFolio_vanPhaiChan() {
        DatPhong datPhong = checkedInBooking();
        flushAndClear();
        loginAs("RECEPTIONIST");

        assertThatThrownBy(() -> datPhongService.checkOutLuuTru(datPhong.getId()))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("dư nợ");
    }

    @Test
    @DisplayName("Quyết toán xong: check-out thành công")
    void checkOut_sauQuyetToan_thanhCong() {
        DatPhong datPhong = checkedInBooking();
        String folioId = openFolio(datPhong.getId());
        flushAndClear();
        folioService.thanhToanQuyetToanFolio(folioId, null);
        flushAndClear();
        loginAs("RECEPTIONIST");

        assertThat(datPhongService.checkOutLuuTru(datPhong.getId()).getStatus()).isEqualTo(BookingStatus.CHECKED_OUT);
    }

    @Test
    @DisplayName("Khách khác không được check-out đơn của người ta: 403")
    void checkOut_khongPhaiChuDon_403() {
        DatPhong datPhong = checkedInBooking();
        flushAndClear();
        loginAs("GUEST");

        assertThatThrownBy(() -> datPhongService.checkOutLuuTru(datPhong.getId()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.FORBIDDEN);
    }

    /* ================================== Helpers ================================== */

    private DatPhongResponse onlineBooking() {
        DatPhongCreateRequest request = new DatPhongCreateRequest();
        request.setHangPhongId(hangPhong.getId());
        request.setHangPhongIds(List.of(hangPhong.getId()));
        request.setContactName("Khach Folio");
        request.setContactEmail(contactEmail);
        request.setContactPhone("0912345678");
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);
        request.setNumAdults(1);
        request.setNumChildren(0);
        request.setConsentAccepted(true);
        return datPhongService.taoDatPhong(request, null);
    }

    /** Đơn đặt tại quầy, chưa trả tiền, đang lưu trú: toàn bộ tiền phòng là dư nợ khi mở Folio. */
    private DatPhong checkedInBooking() {
        DatPhongCreateRequest request = new DatPhongCreateRequest();
        request.setHangPhongId(hangPhong.getId());
        request.setHangPhongIds(List.of(hangPhong.getId()));
        request.setContactName("Khach Luu Tru");
        request.setContactPhone("0912345678");
        request.setCheckInDate(LocalDate.now());
        request.setCheckOutDate(LocalDate.now().plusDays(1));
        request.setNumAdults(1);
        request.setNumChildren(0);
        DatPhongResponse booking = datPhongService.taoDatPhongTaiQuay(request, null);
        DatPhong datPhong = datPhongRepository.findById(booking.getId()).orElseThrow();
        datPhong.setStatus(BookingStatus.CHECKED_IN);
        return datPhongRepository.saveAndFlush(datPhong);
    }

    private String openFolio(String datPhongId) {
        return folioService.autoCreateFolioForCheckedInBooking(datPhongRepository.findById(datPhongId).orElseThrow()).getId();
    }

    private FolioResponse reload(String folioId) {
        flushAndClear();
        return folioService.layChiTietFolio(folioId);
    }

    private FolioPostChargeRequest charge(TransactionType type, Direction direction, String amount) {
        FolioPostChargeRequest request = new FolioPostChargeRequest();
        request.setTransactionType(type);
        request.setDirection(direction);
        request.setAmount(new BigDecimal(amount));
        request.setDescription("Dịch vụ kiểm thử");
        return request;
    }

    private SepayWebhookPayload webhook(long id, String paymentCode, long amount) {
        SepayWebhookPayload payload = new SepayWebhookPayload();
        payload.setId(id);
        payload.setTransferType("in");
        payload.setTransferAmount(amount);
        payload.setContent(paymentCode + " thanh toan");
        return payload;
    }

    @SuppressWarnings("unchecked")
    private List<BigDecimal> signedAmounts(String folioId) {
        return entityManager.createNativeQuery("select signed_amount from giao_dich_so_khach where so_khach_id = :id")
                .setParameter("id", folioId).getResultList();
    }

    private int sold(LocalDate date) {
        return tonKhoPhongRepository.findById(new HangPhongNgayId(hangPhong.getId(), date))
                .map(TonKhoPhong::getSold).orElse(0);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private void loginAs(String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        CustomUserDetails principal = new CustomUserDetails(UUID.randomUUID().toString(), "test@example.com", "x", UserStatus.ACTIVE, authorities, false);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
