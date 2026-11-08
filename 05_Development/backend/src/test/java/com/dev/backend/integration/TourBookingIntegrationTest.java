package com.dev.backend.integration;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.ParticipantAttendance;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.KhachThamGiaTourRequest;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.DanhGiaResponse;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.KhachThamGiaTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.Tour;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.HangPhongRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.PhongRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.repository.TourRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AdminTourService;
import com.dev.backend.service.DanhGiaService;
import com.dev.backend.service.DatPhongService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.ThanhToanService;
import com.dev.backend.service.TourService;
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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module Tour trên MySQL thật: giữ chỗ nguyên tử, thanh toán, ghi vào phòng, điểm danh tới đánh giá.
 * Mỗi test @Transactional rollback. UPDATE native không qua persistence context nên phải flushAndClear() trước khi đọc lại.
 */
@Transactional
class TourBookingIntegrationTest extends AbstractMysqlIntegrationTest {

    @Autowired
    private TourService tourService;
    @Autowired
    private AdminTourService adminTourService;
    @Autowired
    private DanhGiaService danhGiaService;
    @Autowired
    private ThanhToanService thanhToanService;
    @Autowired
    private PaymentExpirer paymentExpirer;
    @Autowired
    private DatPhongService datPhongService;
    @Autowired
    private FolioService folioService;
    @Autowired
    private TourRepository tourRepository;
    @Autowired
    private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Autowired
    private DatTourRepository datTourRepository;
    @Autowired
    private ThanhToanRepository thanhToanRepository;
    @Autowired
    private NguoiDungRepository nguoiDungRepository;
    @Autowired
    private HangPhongRepository hangPhongRepository;
    @Autowired
    private PhongRepository phongRepository;
    @Autowired
    private DatPhongRepository datPhongRepository;
    @Autowired
    private GiaoDichSoKhachRepository giaoDichSoKhachRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Tour tour;
    private LichKhoiHanhTour lich;
    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toLowerCase();
        tour = tourRepository.saveAndFlush(Tour.builder()
                .code("IT-" + suffix.toUpperCase())
                .name("Tour kiểm thử " + suffix)
                .durationHours(new BigDecimal("6"))
                .pricePerPerson(new BigDecimal("500000"))
                .safetyWarning("An toàn")
                .insuranceInfo("Bảo hiểm")
                .build());
        lich = departure(LocalDate.now().plusDays(5), LocalTime.of(8, 0), 3, null);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /* =============================== Giữ chỗ & sức chứa =============================== */

    @Test
    @DisplayName("Đặt tour: lưu booking PENDING + người tham gia, trừ chỗ trong DB, tạo QR đúng số tiền")
    void datTour_luuBookingVaTruCho() {
        DatTourResponse response = book(2, email("a"), "0900000001");
        flushAndClear();

        assertThat(reloadLich().getBookedSeats()).isEqualTo(2);
        DatTour saved = datTourRepository.findByBookingCode(response.getBookingCode()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(saved.getParticipants()).hasSize(2);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("1000000");
        assertThat(response.getPayment().getAmount()).isEqualByComparingTo("1000000");
        assertThat(thanhToanRepository.findByPaymentCode(response.getPayment().getPaymentCode()).orElseThrow().getPaymentScope().name()).isEqualTo("TOUR_DIRECT");
    }

    @Test
    @DisplayName("BR-BIZ-31: đặt hết chỗ -> lịch FULL; khách sau bị 409; lịch biến khỏi danh sách còn chỗ")
    void datHetCho_lichFull_khachSau409() {
        book(3, email("a"), "0900000001");
        flushAndClear();
        assertThat(reloadLich().getStatus()).isEqualTo(DepartureStatus.FULL);
        assertThat(tourService.getChiTietTour(tour.getId()).getDepartures()).isEmpty();
        flushAndClear();

        assertThatThrownBy(() -> book(1, email("b"), "0900000002"))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
        flushAndClear();
        assertThat(reloadLich().getBookedSeats()).isEqualTo(3);
    }

    @Test
    @DisplayName("BR-BIZ-31: reserveSeats không bán quá sức chứa; releaseSeats không xuống dưới 0")
    void reserveVaRelease_khongVuotGioiHan() {
        assertThat(lichKhoiHanhRepository.reserveSeats(lich.getId(), 4)).isZero();
        assertThat(lichKhoiHanhRepository.reserveSeats(lich.getId(), 3)).isEqualTo(1);
        assertThat(lichKhoiHanhRepository.reserveSeats(lich.getId(), 1)).isZero();
        flushAndClear();
        assertThat(reloadLich().getStatus()).isEqualTo(DepartureStatus.FULL);

        lichKhoiHanhRepository.releaseSeats(lich.getId(), 10);
        flushAndClear();
        assertThat(reloadLich().getBookedSeats()).isZero();
        assertThat(reloadLich().getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("PAY-12: email đã có 2 booking chờ thanh toán: booking thứ 3 bị 409")
    void gioiHanGiuCho_theoEmail() {
        LichKhoiHanhTour second = departure(LocalDate.now().plusDays(6), LocalTime.of(8, 0), 10, null);
        book(1, email("spam"), "0900000001");
        flushAndClear();
        book(1, email("spam"), "0900000002");
        flushAndClear();

        lich = second;
        assertThatThrownBy(() -> book(1, email("spam"), "0900000003"))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("chờ thanh toán");
    }

    @Test
    @DisplayName("Khách có tài khoản đặt trùng lịch: 409")
    void datTrung_409() {
        NguoiDung customer = user("khach", UserStatus.ACTIVE);
        DatTourRequest first = request(1, customer.getEmail(), "0900000001");
        tourService.datTour(first, customer.getEmail());
        flushAndClear();

        assertThatThrownBy(() -> tourService.datTour(request(1, customer.getEmail(), "0900000001"), customer.getEmail()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
    }

    /* =================================== Thanh toán =================================== */

    @Test
    @DisplayName("PAY-02: webhook đủ tiền -> booking CONFIRMED, xếp hàng email lịch trình")
    void webhook_xacNhanBooking() {
        DatTourResponse booking = book(2, email("pay"), "0900000001");
        flushAndClear();

        thanhToanService.xuLyWebhook(webhook(201L, booking), "{}");
        flushAndClear();

        assertThat(datTourRepository.findByBookingCode(booking.getBookingCode()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(notificationCount("TOUR_ITINERARY", booking.getContactEmail())).isEqualTo(1);
    }

    @Test
    @DisplayName("PAY-03: quá hạn -> CANCELLED, hoàn chỗ, lịch FULL mở bán lại, QR FAILED")
    void hetHan_hoanCho_moBanLai() {
        DatTourResponse booking = book(3, email("exp"), "0900000001");
        flushAndClear();
        assertThat(reloadLich().getStatus()).isEqualTo(DepartureStatus.FULL);
        flushAndClear();

        paymentExpirer.expire(booking.getPayment().getPaymentCode());
        flushAndClear();

        assertThat(datTourRepository.findByBookingCode(booking.getBookingCode()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(reloadLich().getBookedSeats()).isZero();
        assertThat(reloadLich().getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
        assertThat(thanhToanRepository.findByPaymentCode(booking.getPayment().getPaymentCode()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    @DisplayName("Tra cứu booking tour bằng mã + email")
    void traCuuBookingTour() {
        DatTourResponse booking = book(1, email("lookup"), "0912345678");
        flushAndClear();

        var result = thanhToanService.traCuuDon(new com.dev.backend.dto.request.TraCuuDonRequest(booking.getBookingCode(), booking.getContactEmail()));

        assertThat(result.getLoaiDon()).isEqualTo("TOUR");
        assertThat(result.getTenDichVu()).isEqualTo(tour.getName());
        assertThat(result.getTongTien()).isEqualByComparingTo("500000");
        assertThat(result.getDaThanhToan()).isEqualByComparingTo("0");
    }

    /* ================================= Ghi vào phòng ================================= */

    @Test
    @DisplayName("PAY-11: lễ tân ghi tour vào phòng: CONFIRMED ngay, Folio tăng đúng tiền tour, không có QR")
    void leTanGhiVaoPhong_ghiFolio() {
        DatPhong stay = checkedInStay();
        loginAs("RECEPTIONIST");
        DatTourRequest request = request(2, null, "0900000001");
        request.setChargeToRoom(true);
        request.setDatPhongId(stay.getId());

        DatTourResponse response = tourService.datTour(request, "le.tan@example.com");
        flushAndClear();

        assertThat(response.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.getPayment()).isNull();
        assertThat(giaoDichSoKhachRepository.existsBySourceRefTypeAndSourceRefId(SourceRefType.TOUR_BOOKING, response.getId())).isTrue();
        assertThat(folioService.layChiTietFolioTheoBookingId(stay.getId()).getBalance())
                .isEqualByComparingTo(stay.getEstimatedTotal().add(new BigDecimal("1000000")));
    }

    /* ========================= Điểm danh -> kết thúc -> đánh giá ========================= */

    @Test
    @DisplayName("UC17-UC19: HDV điểm danh -> đóng danh sách -> kết thúc tour -> khách đánh giá -> admin duyệt -> hiển thị public")
    void trọnVong_diemDanhDenDanhGia() {
        NguoiDung guide = user("hdv", UserStatus.ACTIVE);
        NguoiDung customer = user("khach", UserStatus.ACTIVE);
        NguoiDung admin = user("admin", UserStatus.ACTIVE);
        // Chưa nhập giờ khởi hành -> hạn điểm danh cuối ngày nên không phụ thuộc giờ chạy test
        LichKhoiHanhTour today = departure(LocalDate.now(), null, 10, guide);
        DatTour booking = confirmedBooking(today, customer, "Khách A", "Khách B");
        String firstParticipant = booking.getParticipants().get(0).getId();
        String secondParticipant = booking.getParticipants().get(1).getId();
        flushAndClear();

        assertThat(tourService.getTourManifest(today.getId(), guide.getEmail())).hasSize(1);
        flushAndClear();

        tourService.diemDanhKhachThamGia(booking.getId(), firstParticipant, ParticipantAttendance.PRESENT, guide.getEmail());
        flushAndClear();
        assertThat(datTourRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        tourService.diemDanhKhachThamGia(booking.getId(), secondParticipant, ParticipantAttendance.ABSENT, guide.getEmail());
        flushAndClear();
        assertThat(datTourRepository.findById(booking.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.COMPLETED);

        // Chưa kết thúc tour thì khách chưa được đánh giá (BR-BIZ-35)
        flushAndClear();
        assertThatThrownBy(() -> danhGiaService.guiDanhGia(review(booking.getId()), customer.getEmail()))
                .isInstanceOf(CommonException.class);
        flushAndClear();

        LichKhoiHanhResponse departed = tourService.dongDanhSachDiemDanh(today.getId(), guide.getEmail());
        assertThat(departed.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        flushAndClear();

        LichKhoiHanhResponse completed = tourService.hoanThanhChuyenDi(today.getId(), guide.getEmail());
        assertThat(completed.getStatus()).isEqualTo(DepartureStatus.COMPLETED);
        flushAndClear();
        assertThat(notificationCount("TOUR_REVIEW_INVITE", customer.getEmail())).isEqualTo(1);

        DanhGiaResponse pending = danhGiaService.guiDanhGia(review(booking.getId()), customer.getEmail());
        flushAndClear();
        assertThat(pending.getStatus()).isEqualTo("PENDING_MODERATION");
        assertThat(danhGiaService.getDanhGiaTour(tour.getId(), 0, 10).getTotal()).isZero();
        assertThat(notificationCount("REVIEW_PENDING_MODERATION", null)).isPositive();

        // BR-BIZ-36: gửi lần 2 bị chặn
        flushAndClear();
        assertThatThrownBy(() -> danhGiaService.guiDanhGia(review(booking.getId()), customer.getEmail()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
        flushAndClear();

        danhGiaService.duyetDanhGia(pending.getId(), true, admin.getEmail());
        flushAndClear();

        assertThat(danhGiaService.getDanhGiaTour(tour.getId(), 0, 10).getData()).singleElement()
                .hasFieldOrPropertyWithValue("rating", 5)
                .hasFieldOrPropertyWithValue("status", "APPROVED");
        TourResponse publicTour = tourService.getChiTietTour(tour.getId());
        assertThat(publicTour.getAverageRating()).isEqualTo(5.0);
        assertThat(publicTour.getReviewCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Job tự đóng điểm danh: chuyến quá hạn có khách Có mặt thì DEPARTED; người chưa điểm danh thành Vắng")
    void jobTuDong_dongChuyenQuaHan() {
        NguoiDung guide = user("hdv", UserStatus.ACTIVE);
        LichKhoiHanhTour yesterday = departure(LocalDate.now().minusDays(1), LocalTime.of(8, 0), 10, guide);
        DatTour booking = confirmedBooking(yesterday, null, "Khách A", "Khách B");
        booking.getParticipants().get(0).setAttendanceStatus(ParticipantAttendance.PRESENT);
        datTourRepository.saveAndFlush(booking);
        flushAndClear();

        assertThat(tourService.timLichQuaHanDiemDanh()).contains(yesterday.getId());
        assertThat(tourService.tuDongDongDiemDanh(yesterday.getId())).isTrue();
        flushAndClear();

        LichKhoiHanhTour closed = lichKhoiHanhRepository.findById(yesterday.getId()).orElseThrow();
        assertThat(closed.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        assertThat(closed.getActualDepartureAt()).isEqualTo(LocalDate.now().minusDays(1).atTime(8, 30));
        DatTour reloaded = datTourRepository.findById(booking.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(reloaded.getParticipants()).extracting(KhachThamGiaTour::getAttendanceStatus)
                .containsExactlyInAnyOrder(ParticipantAttendance.PRESENT, ParticipantAttendance.ABSENT);
    }

    /* ==================================== Quản trị ==================================== */

    @Test
    @DisplayName("UC04: tạo tour kèm ảnh + lịch khởi hành -> khách thấy trên trang chi tiết; ngừng bán thì 404")
    void quanTri_taoTourVaNgungBan() {
        TourRequest request = new TourRequest();
        request.setCode("adm-" + suffix);
        request.setName("Tour admin " + suffix);
        request.setDurationHours(new BigDecimal("4"));
        request.setPricePerPerson(new BigDecimal("300000"));
        request.setMinParticipants(1);
        request.setSafetyWarning("An toàn");
        request.setInsuranceInfo("Bảo hiểm");
        request.setImages(List.of("https://example.com/a.jpg"));
        TourResponse created = adminTourService.taoTour(request);
        flushAndClear();

        LichKhoiHanhRequest departureRequest = new LichKhoiHanhRequest();
        departureRequest.setDepartureDate(LocalDate.now().plusDays(7));
        departureRequest.setDepartureTime(LocalTime.of(9, 0));
        departureRequest.setCapacity(5);
        adminTourService.taoLichKhoiHanh(created.getId(), departureRequest);
        flushAndClear();

        TourResponse publicView = tourService.getChiTietTour(created.getId());
        assertThat(publicView.getCode()).isEqualTo("ADM-" + suffix.toUpperCase());
        assertThat(publicView.getImages()).containsExactly("https://example.com/a.jpg");
        assertThat(publicView.getDepartures()).hasSize(1);
        flushAndClear();

        adminTourService.capNhatTrangThaiBan(created.getId(), false);
        flushAndClear();
        assertThatThrownBy(() -> tourService.getChiTietTour(created.getId()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("BR-LEGAL-19 / BR-BIZ-09: có khách đặt: không giảm sức chứa dưới số đã bán, không xóa được tour")
    void quanTri_chanKhiCoBooking() {
        book(2, email("a"), "0900000001");
        flushAndClear();

        LichKhoiHanhRequest shrink = new LichKhoiHanhRequest();
        shrink.setDepartureDate(lich.getDepartureDate());
        shrink.setDepartureTime(lich.getDepartureTime());
        shrink.setCapacity(1);
        assertThatThrownBy(() -> adminTourService.capNhatLichKhoiHanh(lich.getId(), shrink))
                .isInstanceOf(CommonException.class);
        flushAndClear();

        assertThatThrownBy(() -> adminTourService.xoaTour(tour.getId()))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
    }

    /* ================================== Helpers ================================== */

    private LichKhoiHanhTour departure(LocalDate date, LocalTime time, int capacity, NguoiDung guide) {
        return lichKhoiHanhRepository.saveAndFlush(LichKhoiHanhTour.builder()
                .tour(tour).departureDate(date).departureTime(time).capacity(capacity).bookedSeats(0).guide(guide).build());
    }

    private DatTourResponse book(int participants, String contactEmail, String phone) {
        return tourService.datTour(request(participants, contactEmail, phone), null);
    }

    private DatTourRequest request(int participants, String contactEmail, String phone) {
        DatTourRequest request = new DatTourRequest();
        request.setLichKhoiHanhId(lich.getId());
        request.setNumParticipants(participants);
        request.setContactName("Khách Tích Hợp");
        request.setContactEmail(contactEmail);
        request.setContactPhone(phone);
        List<KhachThamGiaTourRequest> list = new ArrayList<>();
        for (int index = 0; index < participants; index++) {
            KhachThamGiaTourRequest participant = new KhachThamGiaTourRequest();
            participant.setFullName("Khách " + (index + 1));
            list.add(participant);
        }
        request.setParticipants(list);
        return request;
    }

    /** Booking đã xác nhận cho chuyến không còn đặt mới được (hôm nay / hôm qua), tạo trực tiếp qua repository. */
    private DatTour confirmedBooking(LichKhoiHanhTour departure, NguoiDung customer, String... participantNames) {
        DatTour booking = DatTour.builder()
                .bookingCode(("IT-" + UUID.randomUUID().toString().replace("-", "")).substring(0, 20).toUpperCase())
                .lichKhoiHanh(departure)
                .nguoiDung(customer)
                .contactName("Khách Tích Hợp")
                .contactPhone("0900000001")
                .numParticipants(participantNames.length)
                .unitPrice(new BigDecimal("500000"))
                .status(BookingStatus.CONFIRMED)
                .build();
        for (int index = 0; index < participantNames.length; index++) {
            booking.getParticipants().add(KhachThamGiaTour.builder()
                    .datTour(booking).sortOrder(index + 1).fullName(participantNames[index]).build());
        }
        return datTourRepository.saveAndFlush(booking);
    }

    private DatPhong checkedInStay() {
        String roomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        HangPhong hangPhong = hangPhongRepository.saveAndFlush(HangPhong.builder()
                .code("R" + roomSuffix).name("Stay " + roomSuffix).basePrice(new BigDecimal("1000000")).build());
        phongRepository.saveAndFlush(Phong.builder()
                .hangPhong(hangPhong).roomNumber(roomSuffix).floorNo(9).serviceStatus(ServiceStatus.IN_SERVICE).build());
        DatPhongCreateRequest request = new DatPhongCreateRequest();
        request.setHangPhongId(hangPhong.getId());
        request.setHangPhongIds(List.of(hangPhong.getId()));
        request.setContactName("Khách Lưu Trú");
        request.setContactPhone("0912345678");
        request.setCheckInDate(LocalDate.now());
        request.setCheckOutDate(LocalDate.now().plusDays(1));
        request.setNumAdults(1);
        request.setNumChildren(0);
        DatPhongResponse booking = datPhongService.taoDatPhongTaiQuay(request, null);
        DatPhong stay = datPhongRepository.findById(booking.getId()).orElseThrow();
        stay.setStatus(BookingStatus.CHECKED_IN);
        DatPhong saved = datPhongRepository.saveAndFlush(stay);
        flushAndClear();
        return saved;
    }

    private NguoiDung user(String prefix, UserStatus status) {
        NguoiDung user = new NguoiDung();
        user.setEmail(prefix + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com");
        user.setPasswordHash("x");
        user.setFullName("Người " + prefix);
        user.setStatus(status);
        return nguoiDungRepository.saveAndFlush(user);
    }

    private DanhGiaRequest review(String datTourId) {
        DanhGiaRequest request = new DanhGiaRequest();
        request.setDatTourId(datTourId);
        request.setRating(5);
        request.setComment("Rất tuyệt");
        return request;
    }

    private SepayWebhookPayload webhook(long id, DatTourResponse booking) {
        SepayWebhookPayload payload = new SepayWebhookPayload();
        payload.setId(id);
        payload.setTransferType("in");
        payload.setTransferAmount(booking.getPayment().getAmount().longValue());
        payload.setContent(booking.getPayment().getPaymentCode());
        return payload;
    }

    private String email(String prefix) {
        return prefix + "." + suffix + "@example.com";
    }

    private LichKhoiHanhTour reloadLich() {
        entityManager.clear();
        return lichKhoiHanhRepository.findById(lich.getId()).orElseThrow();
    }

    private long notificationCount(String templateCode, String recipient) {
        var query = entityManager.createNativeQuery(
                "select count(*) from nhat_ky_thong_bao where template_code = :template"
                        + (recipient != null ? " and recipient = :recipient" : ""));
        query.setParameter("template", templateCode);
        if (recipient != null) {
            query.setParameter("recipient", recipient);
        }
        return ((Number) query.getSingleResult()).longValue();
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
