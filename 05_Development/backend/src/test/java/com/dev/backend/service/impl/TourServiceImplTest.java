package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.ParticipantAttendance;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.KhachThamGiaTourRequest;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.KhachThamGiaTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyThongBao;
import com.dev.backend.entity.SoKhach;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.entity.Tour;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DanhGiaRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.NhatKyThongBaoRepository;
import com.dev.backend.repository.SoKhachRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.repository.TourRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.payment.ThanhToanFactory;
import org.assertj.core.api.ThrowableAssert;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * UC16 đặt tour (BR-BIZ-31/32, PAY-11/12), xác nhận / hủy booking, UC17 điểm danh (BR17-*).
 * Dùng TourMapper thật để kiểm tra đúng quy tắc thời gian (isBookable, hạn điểm danh).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TourServiceImplTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String LICH_ID = "lich-1";
    private static final String GUIDE_EMAIL = "hdv@example.com";

    @Mock
    private TourRepository tourRepository;
    @Mock
    private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Mock
    private DatTourRepository datTourRepository;
    @Mock
    private NguoiDungRepository nguoiDungRepository;
    @Mock
    private DatPhongRepository datPhongRepository;
    @Mock
    private SoKhachRepository soKhachRepository;
    @Mock
    private GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock
    private NhatKyThongBaoRepository nhatKyThongBaoRepository;
    @Mock
    private DanhGiaRepository danhGiaRepository;
    @Mock
    private ThanhToanRepository thanhToanRepository;
    @Mock
    private ThanhToanFactory thanhToanFactory;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private BookingEmailService bookingEmailService;
    @Mock
    private FolioService folioService;
    @Spy
    private TourMapper tourMapper = new TourMapper();

    @InjectMocks
    private TourServiceImpl service;

    private Tour tour;
    private LichKhoiHanhTour lich;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tourMapper, "datPhongRepository", datPhongRepository);
        ReflectionTestUtils.setField(tourMapper, "datTourRepository", datTourRepository);
        tour = Tour.builder().code("DANANG").name("Khám phá Đà Nẵng").pricePerPerson(new BigDecimal("550000")).minParticipants(1).build();
        tour.setId("tour-1");
        lich = departure(today().plusDays(5), LocalTime.of(8, 0), 10, 0);
        when(lichKhoiHanhRepository.findById(LICH_ID)).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findByIdForUpdate(LICH_ID)).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.reserveSeats(eq(LICH_ID), anyInt())).thenReturn(1);
        when(thanhToanFactory.taoHoacLayChoDatTour(any())).thenReturn(ThanhToan.builder().paymentCode("PNABCD2345").build());
        when(thanhToanFactory.toResponse(any())).thenReturn(ThanhToanResponse.builder().paymentCode("PNABCD2345").build());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /* ================================ Đặt tour (UC16) ================================ */

    @Test
    @DisplayName("Khách vãng lai đặt tour: giữ chỗ nguyên tử, booking PENDING, mã TOUR-yyyyMMdd-XXXXXX, có QR, email viết thường")
    void datTour_khachVangLai_thanhCong() {
        DatTourRequest request = request(2);
        request.setContactEmail(" KHACH@Example.COM ");

        DatTourResponse response = service.datTour(request, null);

        verify(lichKhoiHanhRepository).reserveSeats(LICH_ID, 2);
        assertThat(response.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.getBookingCode()).matches("TOUR-\\d{8}-[0-9A-F]{6}").hasSize(20);
        assertThat(response.getContactEmail()).isEqualTo("khach@example.com");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("1100000");
        assertThat(response.getParticipants()).hasSize(2);
        assertThat(response.getPayment().getPaymentCode()).isEqualTo("PNABCD2345");
        verifyNoInteractions(giaoDichSoKhachRepository, bookingEmailService);
    }

    @Test
    @DisplayName("PAY-08: khách online không có email: 400")
    void datTour_khongCoEmail_400() {
        DatTourRequest request = request(1);
        request.setContactEmail(" ");

        assertStatus(() -> service.datTour(request, null), HttpStatus.BAD_REQUEST);
        verify(lichKhoiHanhRepository, never()).reserveSeats(anyString(), anyInt());
    }

    @Test
    @DisplayName("BR-BIZ-04: tài khoản chưa kích hoạt không tự đặt được: 403")
    void datTour_taiKhoanChuaKichHoat_403() {
        NguoiDung user = user("user-1", "khach@example.com", UserStatus.PENDING_VERIFICATION);
        when(nguoiDungRepository.findByEmail("khach@example.com")).thenReturn(Optional.of(user));

        assertStatus(() -> service.datTour(request(1), "khach@example.com"), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Lịch khởi hành không tồn tại: 404")
    void datTour_lichKhongTonTai_404() {
        when(lichKhoiHanhRepository.findById(LICH_ID)).thenReturn(Optional.empty());

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Tour ngừng mở bán: 400")
    void datTour_tourNgungBan_400() {
        tour.setIsActive(false);

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.BAD_REQUEST);
    }

    @ParameterizedTest
    @EnumSource(value = DepartureStatus.class, names = {"FULL", "DEPARTED", "COMPLETED", "CANCELLED"})
    @DisplayName("Lịch không còn SCHEDULED: 409")
    void datTour_lichKhongConNhanKhach_409(DepartureStatus status) {
        lich.setStatus(status);

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("BR-BIZ-32: tour đã qua ngày khởi hành: 400")
    void datTour_daQuaNgay_400() {
        lich.setDepartureDate(today().minusDays(1));

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR-BIZ-32: khởi hành trong vòng 2 giờ tới: 400")
    void datTour_khoiHanhTrong2Gio_400() {
        LocalDateTime soon = now().plusMinutes(90);
        lich.setDepartureDate(soon.toLocalDate());
        lich.setDepartureTime(soon.toLocalTime());

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Khách đã có booking còn hiệu lực cho cùng lịch: 409")
    void datTour_daDatTrung_409() {
        NguoiDung user = user("user-1", "khach@example.com", UserStatus.ACTIVE);
        when(nguoiDungRepository.findByEmail("khach@example.com")).thenReturn(Optional.of(user));
        when(datTourRepository.existsByNguoiDung_IdAndLichKhoiHanh_IdAndStatusIn(eq("user-1"), eq(LICH_ID), any())).thenReturn(true);

        assertStatus(() -> service.datTour(request(1), "khach@example.com"), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("UC16: số người khai báo khác số người tham gia đã nhập: 400")
    void datTour_thieuNguoiThamGia_400() {
        DatTourRequest request = request(1);
        request.setNumParticipants(3);

        assertThatThrownBy(() -> service.datTour(request, null))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("Vui lòng nhập đủ thông tin 3 người tham gia");
    }

    @Test
    @DisplayName("Chỉ 1 người được đánh dấu là người đặt tour")
    void datTour_haiNguoiDat_400() {
        DatTourRequest request = request(2);
        request.getParticipants().forEach(k -> k.setIsBooker(true));

        assertThatThrownBy(() -> service.datTour(request, null))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("Chỉ một người");
    }

    @Test
    @DisplayName("Dưới số người tối thiểu của tour: 400")
    void datTour_duoiToiThieu_400() {
        tour.setMinParticipants(2);

        assertThatThrownBy(() -> service.datTour(request(1), null))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("tối thiểu 2");
    }

    @Test
    @DisplayName("BR-LEGAL-19: vượt số chỗ còn lại: 409, báo rõ số chỗ, không trừ chỗ")
    void datTour_vuotChoConLai_409() {
        lich.setBookedSeats(9);

        assertThatThrownBy(() -> service.datTour(request(2), null))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("Chỗ còn lại: 1")
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
        verify(lichKhoiHanhRepository, never()).reserveSeats(anyString(), anyInt());
    }

    @Test
    @DisplayName("BR-BIZ-31: hai khách tranh chỗ cuối, UPDATE nguyên tử trả 0: 409, không tạo booking")
    void datTour_tranhChoCuoi_409() {
        when(lichKhoiHanhRepository.reserveSeats(LICH_ID, 1)).thenReturn(0);

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.CONFLICT);
        verify(datTourRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("PAY-12: quá 2 booking chờ thanh toán theo email hoặc SĐT: 409")
    void datTour_quaGioiHanGiuCho_409() {
        when(datTourRepository.countByContactEmailIgnoreCaseAndStatus("khach@example.com", BookingStatus.PENDING)).thenReturn(1L);
        when(datTourRepository.countByContactPhoneAndStatus("0912345678", BookingStatus.PENDING)).thenReturn(2L);

        assertStatus(() -> service.datTour(request(1), null), HttpStatus.CONFLICT);
        verify(lichKhoiHanhRepository, never()).reserveSeats(anyString(), anyInt());
    }

    @Test
    @DisplayName("BR16-2: ghi vào phòng khi chưa đăng nhập: 400")
    void datTour_ghiVaoPhong_chuaDangNhap_400() {
        DatTourRequest request = request(1);
        request.setChargeToRoom(true);

        assertStatus(() -> service.datTour(request, null), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR16-2: ghi vào phòng khi khách không đang lưu trú: 400")
    void datTour_ghiVaoPhong_khongLuuTru_400() {
        when(nguoiDungRepository.findByEmail("khach@example.com")).thenReturn(Optional.of(user("user-1", "khach@example.com", UserStatus.ACTIVE)));
        when(datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc("user-1", BookingStatus.CHECKED_IN)).thenReturn(Optional.empty());
        DatTourRequest request = request(1);
        request.setChargeToRoom(true);

        assertStatus(() -> service.datTour(request, "khach@example.com"), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Ghi vào phòng hợp lệ: xác nhận ngay, ghi DEBIT vào Folio đang mở, không tạo QR, gửi email lịch trình")
    void datTour_ghiVaoPhong_ghiFolioVaXacNhan() {
        NguoiDung user = user("user-1", "khach@example.com", UserStatus.ACTIVE);
        DatPhong stay = new DatPhong();
        stay.setId("stay-1");
        SoKhach folio = SoKhach.builder().build();
        folio.setId("folio-1");
        when(nguoiDungRepository.findByEmail("khach@example.com")).thenReturn(Optional.of(user));
        when(datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc("user-1", BookingStatus.CHECKED_IN)).thenReturn(Optional.of(stay));
        when(soKhachRepository.findByDatPhong_IdAndStatus("stay-1", OpenClosedStatus.OPEN)).thenReturn(Optional.of(folio));
        when(datPhongRepository.findModule3RoomNumberByBookingId("stay-1")).thenReturn(Optional.of("DGV-T5"));
        DatTourRequest request = request(2);
        request.setChargeToRoom(true);

        DatTourResponse response = service.datTour(request, "khach@example.com");

        assertThat(response.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.getPayment()).isNull();
        assertThat(response.getRoomNumber()).isEqualTo("DGV-T5");
        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq(TransactionType.TOUR.name()), eq(Direction.DEBIT.name()),
                eq(new BigDecimal("1100000")), anyString(), eq(SourceRefType.TOUR_BOOKING.name()), any(), any(), any());
        verify(thanhToanFactory, never()).taoHoacLayChoDatTour(any());
        verify(bookingEmailService).guiEmailDatTourThanhCong(any());
    }

    @Test
    @DisplayName("Lễ tân đặt hộ: không gắn tài khoản nhân viên vào booking, không giới hạn giữ chỗ, email không bắt buộc")
    void datTour_leTanDatHo_khongGanTaiKhoanNhanVien() {
        loginAs("le-tan", "RECEPTIONIST");
        DatTourRequest request = request(1);
        request.setContactEmail(null);

        DatTourResponse response = service.datTour(request, "le.tan@example.com");

        assertThat(response.getCustomerId()).isNull();
        verify(nguoiDungRepository, never()).findByEmail(anyString());
        verify(datTourRepository, never()).countByContactPhoneAndStatus(anyString(), any());
    }

    @Test
    @DisplayName("Lễ tân gắn booking vào tài khoản khách đã vô hiệu hóa: 400")
    void datTour_leTan_taiKhoanKhachVoHieu_400() {
        loginAs("le-tan", "RECEPTIONIST");
        when(nguoiDungRepository.findById("khach-1")).thenReturn(Optional.of(user("khach-1", "k@example.com", UserStatus.DISABLED)));
        DatTourRequest request = request(1);
        request.setCustomerId("khach-1");

        assertStatus(() -> service.datTour(request, "le.tan@example.com"), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("PAY-11: lễ tân ghi vào phòng nhưng lượt lưu trú không CHECKED_IN: 400")
    void datTour_leTan_ghiVaoPhong_khongCheckedIn_400() {
        loginAs("le-tan", "RECEPTIONIST");
        when(datPhongRepository.findByIdAndStatus("stay-1", BookingStatus.CHECKED_IN)).thenReturn(Optional.empty());
        DatTourRequest request = request(1);
        request.setChargeToRoom(true);
        request.setDatPhongId("stay-1");

        assertStatus(() -> service.datTour(request, "le.tan@example.com"), HttpStatus.BAD_REQUEST);
    }

    /* ============================== Xem booking (IDOR) ============================== */

    @Test
    @DisplayName("Xem chi tiết booking: người khác 403, chủ booking và nhân viên xem được")
    void chiTietBooking_chongIdor() {
        DatTour booking = booking(BookingStatus.CONFIRMED);
        booking.setNguoiDung(user("user-1", "chu@example.com", UserStatus.ACTIVE));
        when(datTourRepository.findByBookingCode("TOUR-1")).thenReturn(Optional.of(booking));

        assertStatus(() -> service.getChiTietBooking("TOUR-1", "nguoi.khac@example.com", false), HttpStatus.FORBIDDEN);
        assertThat(service.getChiTietBooking("TOUR-1", "CHU@example.com", false).getId()).isEqualTo("booking-1");
        assertThat(service.getChiTietBooking("TOUR-1", "nhan.vien@example.com", true).getId()).isEqualTo("booking-1");
    }

    @Test
    @DisplayName("Booking của khách vãng lai: khách đăng nhập bất kỳ không xem được")
    void chiTietBooking_khongCoChu_403() {
        when(datTourRepository.findByBookingCode("TOUR-1")).thenReturn(Optional.of(booking(BookingStatus.CONFIRMED)));

        assertStatus(() -> service.getChiTietBooking("TOUR-1", "ai.do@example.com", false), HttpStatus.FORBIDDEN);
    }

    /* ============================ Xác nhận / hủy booking ============================ */

    @Test
    @DisplayName("SePay báo đủ tiền: PENDING -> CONFIRMED, xếp email lịch trình kèm liên hệ HDV, gửi email xác nhận")
    void xacNhanDaThanhToan_chuyenConfirmed() {
        DatTour booking = booking(BookingStatus.PENDING);
        booking.setContactEmail("khach@example.com");
        lich.setGuide(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE));
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));

        service.xacNhanDaThanhToan("booking-1");

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        ArgumentCaptor<NhatKyThongBao> notification = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository).save(notification.capture());
        assertThat(notification.getValue().getTemplateCode()).isEqualTo("TOUR_ITINERARY");
        assertThat(notification.getValue().getRecipient()).isEqualTo("khach@example.com");
        assertThat(notification.getValue().getPayload()).contains(GUIDE_EMAIL);
        verify(bookingEmailService).guiEmailDatTourThanhCong(booking);
    }

    @Test
    @DisplayName("Webhook gửi lại khi đã xác nhận: idempotent, không gửi email lần 2")
    void xacNhanDaThanhToan_idempotent() {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(BookingStatus.CONFIRMED)));

        service.xacNhanDaThanhToan("booking-1");

        verifyNoInteractions(bookingEmailService, nhatKyThongBaoRepository);
    }

    @Test
    @DisplayName("Đơn tại quầy không có email: vẫn xác nhận, bỏ qua email lịch trình")
    void xacNhanDaThanhToan_khongCoEmail_boQuaThongBao() {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(BookingStatus.PENDING)));

        service.xacNhanDaThanhToan("booking-1");

        verify(nhatKyThongBaoRepository, never()).save(any());
    }

    @Test
    @DisplayName("PAY-03: quá hạn giữ chỗ: hoàn chỗ, booking CANCELLED, vô hiệu QR đang chờ")
    void huyQuaHan_hoanChoVaVoHieuQr() {
        DatTour booking = booking(BookingStatus.PENDING);
        booking.setNumParticipants(3);
        ThanhToan qr = ThanhToan.builder().paymentCode("PNABCD2345").build();
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));
        when(thanhToanRepository.findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc("booking-1", PaymentStatus.INITIATED)).thenReturn(Optional.of(qr));

        service.huyDoQuaHanThanhToan("booking-1");

        verify(lichKhoiHanhRepository).releaseSeats(LICH_ID, 3);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledAt()).isNotNull();
        assertThat(qr.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"CONFIRMED", "COMPLETED", "CANCELLED", "NO_SHOW"})
    @DisplayName("Booking không còn PENDING: job hủy không đụng tới, không hoàn chỗ")
    void huyQuaHan_khongConPending_boQua(BookingStatus status) {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(status)));

        service.huyDoQuaHanThanhToan("booking-1");

        verify(lichKhoiHanhRepository, never()).releaseSeats(anyString(), anyInt());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"COMPLETED", "NO_SHOW", "PENDING"})
    @DisplayName("Admin chỉ được đặt CONFIRMED / CANCELLED")
    void adminCapNhat_trangThaiKhongChoPhep_400(BookingStatus status) {
        assertStatus(() -> service.adminCapNhatTrangThai("booking-1", status), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Admin xác nhận booking chưa thanh toán: 400 (hệ thống tự xác nhận khi nhận đủ tiền)")
    void adminXacNhan_chuaThanhToan_400() {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(BookingStatus.PENDING)));
        when(thanhToanRepository.existsByDatTour_IdAndStatus("booking-1", PaymentStatus.SUCCEEDED)).thenReturn(false);

        assertStatus(() -> service.adminCapNhatTrangThai("booking-1", BookingStatus.CONFIRMED), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Admin xác nhận booking đã thanh toán: CONFIRMED")
    void adminXacNhan_daThanhToan_ok() {
        DatTour booking = booking(BookingStatus.PENDING);
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));
        when(thanhToanRepository.existsByDatTour_IdAndStatus("booking-1", PaymentStatus.SUCCEEDED)).thenReturn(true);

        assertThat(service.adminCapNhatTrangThai("booking-1", BookingStatus.CONFIRMED).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    @DisplayName("Admin hủy booking chưa thanh toán: hoàn chỗ")
    void adminHuy_pending_hoanCho() {
        DatTour booking = booking(BookingStatus.PENDING);
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));

        assertThat(service.adminCapNhatTrangThai("booking-1", BookingStatus.CANCELLED).getStatus()).isEqualTo(BookingStatus.CANCELLED);
        verify(lichKhoiHanhRepository).releaseSeats(LICH_ID, booking.getNumParticipants());
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"CANCELLED", "COMPLETED", "NO_SHOW"})
    @DisplayName("Booking đã kết thúc: admin không đổi được sang CONFIRMED")
    void adminXacNhan_daKetThuc_400(BookingStatus status) {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(status)));

        assertStatus(() -> service.adminCapNhatTrangThai("booking-1", BookingStatus.CONFIRMED), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Booking đã xác nhận (đã trả tiền): admin không hủy được vì dự án không hỗ trợ hoàn tiền")
    void adminHuy_daXacNhan_400() {
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking(BookingStatus.CONFIRMED)));

        assertStatus(() -> service.adminCapNhatTrangThai("booking-1", BookingStatus.CANCELLED), HttpStatus.BAD_REQUEST);
    }

    /* ============================== UC17: Điểm danh HDV ============================== */

    @Test
    @DisplayName("BR-BIZ-34: HDV không được phân công: 403")
    void diemDanh_saiHdv_403() {
        openToday();
        lich.setGuide(user("guide-2", "hdv.khac@example.com", UserStatus.ACTIVE));
        givenBooking(BookingStatus.CONFIRMED);

        assertStatus(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Chuyến chưa phân công HDV: 403")
    void diemDanh_chuaPhanCong_403() {
        openToday();
        lich.setGuide(null);
        givenBooking(BookingStatus.CONFIRMED);

        assertStatus(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("HDV chỉ được điểm danh COMPLETED / NO_SHOW")
    void diemDanh_trangThaiKhongHopLe_400() {
        assertStatus(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.CANCELLED, GUIDE_EMAIL), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR17-11: chưa đến ngày khởi hành: 409")
    void diemDanh_chuaDenNgay_409() {
        lich.setGuide(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE));
        givenBooking(BookingStatus.CONFIRMED);

        assertThatThrownBy(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("Chưa đến ngày khởi hành")
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("BR17-12: quá giờ khởi hành + 30 phút: 409")
    void diemDanh_quaHan_409() {
        lich.setGuide(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE));
        lich.setDepartureDate(today().minusDays(1));
        lich.setDepartureTime(LocalTime.of(8, 0));
        givenBooking(BookingStatus.CONFIRMED);

        assertThatThrownBy(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("quá hạn điểm danh");
    }

    @Test
    @DisplayName("EF17-C: chuyến đã đóng danh sách: 409")
    void diemDanh_daDongDanhSach_409() {
        openToday();
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(now());
        givenBooking(BookingStatus.CONFIRMED);

        assertThatThrownBy(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đã đóng");
    }

    @Test
    @DisplayName("EF17-E: chuyến đã hủy: 409")
    void diemDanh_chuyenDaHuy_409() {
        openToday();
        lich.setStatus(DepartureStatus.CANCELLED);
        givenBooking(BookingStatus.CONFIRMED);

        assertThatThrownBy(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đã bị hủy");
    }

    @ParameterizedTest
    @EnumSource(value = BookingStatus.class, names = {"PENDING", "CANCELLED"})
    @DisplayName("Chỉ điểm danh được đơn đã xác nhận")
    void diemDanh_donChuaXacNhan_400(BookingStatus status) {
        openToday();
        givenBooking(status);

        assertStatus(() -> service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.COMPLETED, GUIDE_EMAIL), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Điểm danh cả đơn: áp cùng kết quả cho mọi người tham gia")
    void diemDanhCaDon_apChoMoiNguoi() {
        openToday();
        DatTour booking = givenBooking(BookingStatus.CONFIRMED);
        addParticipants(booking, "p1", "p2");

        service.huongDanVienCapNhatTrangThai("booking-1", BookingStatus.NO_SHOW, GUIDE_EMAIL);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.NO_SHOW);
        assertThat(booking.getParticipants()).allMatch(k -> k.getAttendanceStatus() == ParticipantAttendance.ABSENT);
    }

    @Test
    @DisplayName("Điểm danh từng người: chưa đủ thì CONFIRMED; có người Có mặt thì COMPLETED; tất cả Vắng thì NO_SHOW")
    void diemDanhTungNguoi_suyTrangThaiDon() {
        openToday();
        DatTour booking = givenBooking(BookingStatus.CONFIRMED);
        addParticipants(booking, "p1", "p2");

        service.diemDanhKhachThamGia("booking-1", "p1", ParticipantAttendance.ABSENT, GUIDE_EMAIL);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        service.diemDanhKhachThamGia("booking-1", "p2", ParticipantAttendance.PRESENT, GUIDE_EMAIL);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.COMPLETED);

        service.diemDanhKhachThamGia("booking-1", "p2", ParticipantAttendance.ABSENT, GUIDE_EMAIL);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.NO_SHOW);
    }

    @Test
    @DisplayName("Điểm danh: kết quả null 400; người không thuộc đơn 404")
    void diemDanhTungNguoi_duLieuSai() {
        openToday();
        DatTour booking = givenBooking(BookingStatus.CONFIRMED);
        addParticipants(booking, "p1");

        assertStatus(() -> service.diemDanhKhachThamGia("booking-1", "p1", null, GUIDE_EMAIL), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.diemDanhKhachThamGia("booking-1", "khong-co", ParticipantAttendance.PRESENT, GUIDE_EMAIL), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Ghi chú điểm danh: cắt khoảng trắng, chuỗi rỗng thành null, quá 500 ký tự 400")
    void ghiChuDiemDanh() {
        openToday();
        DatTour booking = givenBooking(BookingStatus.CONFIRMED);

        service.capNhatGhiChuDiemDanh("booking-1", "  Khách đến muộn  ", GUIDE_EMAIL);
        assertThat(booking.getAttendanceNote()).isEqualTo("Khách đến muộn");

        service.capNhatGhiChuDiemDanh("booking-1", "   ", GUIDE_EMAIL);
        assertThat(booking.getAttendanceNote()).isNull();

        assertStatus(() -> service.capNhatGhiChuDiemDanh("booking-1", "x".repeat(501), GUIDE_EMAIL), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Danh sách đoàn khách: chỉ HDV được phân công, không gồm đơn PENDING / CANCELLED")
    void manifest_chiHdvDuocPhanCong() {
        lich.setGuide(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE));
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(booking(BookingStatus.CONFIRMED)));

        assertThat(service.getTourManifest(LICH_ID, GUIDE_EMAIL)).hasSize(1);
        verify(datTourRepository).findByLichKhoiHanhExcludingStatuses(LICH_ID, List.of(BookingStatus.PENDING, BookingStatus.CANCELLED));
        assertStatus(() -> service.getTourManifest(LICH_ID, "hdv.khac@example.com"), HttpStatus.FORBIDDEN);
    }

    /* ======================== UC17: Đóng danh sách & kết thúc tour ======================== */

    @Test
    @DisplayName("EF17-B: còn đơn chưa điểm danh: 409 kèm danh sách id để giao diện làm nổi bật")
    void dongDanhSach_conChuaDiemDanh_409() {
        openToday();
        DatTour pending = booking(BookingStatus.CONFIRMED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(pending));

        assertThatThrownBy(() -> service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class)
                .hasFieldOrPropertyWithValue("data", List.of("booking-1"))
                .hasFieldOrPropertyWithValue("httpStatus", HttpStatus.CONFLICT);
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("BR17-13: tất cả Vắng mặt hoặc không có khách: không thể khởi hành")
    void dongDanhSach_khongCoKhachCoMat_409() {
        openToday();
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(booking(BookingStatus.NO_SHOW)));
        assertThatThrownBy(() -> service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class).hasMessageContaining("đều Vắng mặt");

        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of());
        assertThatThrownBy(() -> service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class).hasMessageContaining("không có khách nào");
    }

    @Test
    @DisplayName("Đóng danh sách hợp lệ: DEPARTED, ghi giờ khởi hành thực tế, audit số Có mặt / Vắng")
    void dongDanhSach_hopLe_chuyenDeparted() {
        openToday();
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any()))
                .thenReturn(List.of(booking(BookingStatus.COMPLETED), booking(BookingStatus.NO_SHOW)));

        LichKhoiHanhResponse response = service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL);

        assertThat(response.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        assertThat(lich.getActualDepartureAt()).isNotNull();
        verify(auditLogService).log(AuditAction.TOUR_ATTENDANCE_CLOSED, "LICH_KHOI_HANH_TOUR", LICH_ID, "coMat=1;vangMat=1");
    }

    @Test
    @DisplayName("EF17-F: đóng lần 2 không ghi đè giờ khởi hành thực tế; chuyến hủy cũng bị chặn")
    void dongDanhSach_daDongHoacDaHuy_409() {
        openToday();
        LocalDateTime firstClose = now().minusHours(1);
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(firstClose);

        assertStatus(() -> service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL), HttpStatus.CONFLICT);
        assertThat(lich.getActualDepartureAt()).isEqualTo(firstClose);

        lich.setStatus(DepartureStatus.CANCELLED);
        assertStatus(() -> service.dongDanhSachDiemDanh(LICH_ID, GUIDE_EMAIL), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Kết thúc tour: phải đóng danh sách trước; đã kết thúc / đã hủy thì 409")
    void ketThucTour_sai_trangThai_409() {
        openToday();
        assertThatThrownBy(() -> service.hoanThanhChuyenDi(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class).hasMessageContaining("Phải đóng danh sách");

        lich.setStatus(DepartureStatus.COMPLETED);
        assertThatThrownBy(() -> service.hoanThanhChuyenDi(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class).hasMessageContaining("đã được kết thúc");

        lich.setStatus(DepartureStatus.CANCELLED);
        assertThatThrownBy(() -> service.hoanThanhChuyenDi(LICH_ID, GUIDE_EMAIL))
                .isInstanceOf(CommonException.class).hasMessageContaining("đã bị hủy");
    }

    @Test
    @DisplayName("Kết thúc tour: COMPLETED, chỉ mời đánh giá đơn Có mặt và có tài khoản (BR17-9)")
    void ketThucTour_chiMoiKhachCoMat() {
        openToday();
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(now());
        DatTour present = booking(BookingStatus.COMPLETED);
        present.setNguoiDung(user("user-1", "khach@example.com", UserStatus.ACTIVE));
        DatTour absent = booking(BookingStatus.NO_SHOW);
        absent.setNguoiDung(user("user-2", "vang@example.com", UserStatus.ACTIVE));
        DatTour presentNoAccount = booking(BookingStatus.COMPLETED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(present, absent, presentNoAccount));

        LichKhoiHanhResponse response = service.hoanThanhChuyenDi(LICH_ID, GUIDE_EMAIL);

        assertThat(response.getStatus()).isEqualTo(DepartureStatus.COMPLETED);
        assertThat(lich.getActualCompletionAt()).isNotNull();
        ArgumentCaptor<NhatKyThongBao> invite = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository).save(invite.capture());
        assertThat(invite.getValue().getTemplateCode()).isEqualTo("TOUR_REVIEW_INVITE");
        assertThat(invite.getValue().getRecipient()).isEqualTo("khach@example.com");
    }

    @Test
    @DisplayName("BR17-12: chưa quá hạn: job không đóng danh sách")
    void tuDongDong_chuaQuaHan_false() {
        openToday();

        assertThat(service.tuDongDongDiemDanh(LICH_ID)).isFalse();
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("BR17-13: quá hạn nhưng không có khách Có mặt: giữ nguyên trạng thái chờ admin hủy chuyến")
    void tuDongDong_khongCoKhachCoMat_giuNguyen() {
        overdue();
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(booking(BookingStatus.CONFIRMED)));

        assertThat(service.tuDongDongDiemDanh(LICH_ID)).isFalse();
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("BR17-12: quá hạn, có khách Có mặt: người chưa điểm danh thành Vắng, DEPARTED, giờ khởi hành = hạn điểm danh")
    void tuDongDong_coKhachCoMat_ghiVangVaDong() {
        overdue();
        DatTour partly = booking(BookingStatus.CONFIRMED);
        addParticipants(partly, "p1", "p2");
        partly.getParticipants().get(0).setAttendanceStatus(ParticipantAttendance.PRESENT);
        DatTour untouched = booking(BookingStatus.CONFIRMED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq(LICH_ID), any())).thenReturn(List.of(partly, untouched));

        assertThat(service.tuDongDongDiemDanh(LICH_ID)).isTrue();

        assertThat(partly.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(partly.getParticipants().get(1).getAttendanceStatus()).isEqualTo(ParticipantAttendance.ABSENT);
        assertThat(untouched.getStatus()).isEqualTo(BookingStatus.NO_SHOW);
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        assertThat(lich.getActualDepartureAt()).isEqualTo(TourMapper.attendanceDeadline(lich));
    }

    @Test
    @DisplayName("Lịch sắp tới của HDV: tối đa 90 ngày dù client yêu cầu nhiều hơn")
    void lichSapToi_gioiHan90Ngay() {
        when(nguoiDungRepository.findByEmail(GUIDE_EMAIL)).thenReturn(Optional.of(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE)));

        service.getMyUpcomingTours(GUIDE_EMAIL, 1000);

        verify(lichKhoiHanhRepository).findByGuideBetween("guide-1", today(), today().plusDays(90));
    }

    /* ================================== Helpers ================================== */

    private LocalDate today() {
        return LocalDate.now(VN_ZONE);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(VN_ZONE);
    }

    /** Khởi hành hôm nay, chưa nhập giờ -> hạn điểm danh là cuối ngày nên không phụ thuộc giờ chạy test. */
    private void openToday() {
        lich.setGuide(user("guide-1", GUIDE_EMAIL, UserStatus.ACTIVE));
        lich.setDepartureDate(today());
        lich.setDepartureTime(null);
    }

    private void overdue() {
        lich.setDepartureDate(today().minusDays(1));
        lich.setDepartureTime(LocalTime.of(8, 0));
    }

    private LichKhoiHanhTour departure(LocalDate date, LocalTime time, int capacity, int booked) {
        LichKhoiHanhTour departure = LichKhoiHanhTour.builder()
                .tour(tour).departureDate(date).departureTime(time).capacity(capacity).bookedSeats(booked).build();
        departure.setId(LICH_ID);
        return departure;
    }

    private DatTourRequest request(int participants) {
        DatTourRequest request = new DatTourRequest();
        request.setLichKhoiHanhId(LICH_ID);
        request.setNumParticipants(participants);
        request.setContactName("Khách Tour");
        request.setContactEmail("khach@example.com");
        request.setContactPhone("0912345678");
        List<KhachThamGiaTourRequest> list = new ArrayList<>();
        for (int index = 0; index < participants; index++) {
            KhachThamGiaTourRequest participant = new KhachThamGiaTourRequest();
            participant.setFullName("Khách " + (index + 1));
            list.add(participant);
        }
        request.setParticipants(list);
        return request;
    }

    private DatTour booking(BookingStatus status) {
        DatTour booking = DatTour.builder()
                .bookingCode("TOUR-1").lichKhoiHanh(lich).numParticipants(1)
                .unitPrice(new BigDecimal("550000")).status(status).build();
        booking.setId("booking-1");
        return booking;
    }

    private DatTour givenBooking(BookingStatus status) {
        DatTour booking = booking(status);
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));
        return booking;
    }

    private void addParticipants(DatTour booking, String... ids) {
        for (String id : ids) {
            KhachThamGiaTour participant = KhachThamGiaTour.builder().datTour(booking).fullName(id).build();
            participant.setId(id);
            booking.getParticipants().add(participant);
        }
    }

    private NguoiDung user(String id, String email, UserStatus status) {
        NguoiDung user = new NguoiDung();
        user.setId(id);
        user.setEmail(email);
        user.setStatus(status);
        return user;
    }

    private void loginAs(String userId, String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        CustomUserDetails principal = new CustomUserDetails(userId, userId + "@example.com", "x", UserStatus.ACTIVE, authorities, false);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private void assertStatus(ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOf(CommonException.class).hasFieldOrPropertyWithValue("httpStatus", status);
    }
}
