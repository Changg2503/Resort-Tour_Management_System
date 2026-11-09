package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.ParticipantAttendance;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DatTourRequest;
import com.dev.backend.dto.request.KhachThamGiaTourRequest;
import com.dev.backend.dto.response.DatTourResponse;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC16 Đặt tour · UC17 Điểm danh / Passenger Manifest — Module 4
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-04, BR-BIZ-31, BR-BIZ-32, BR-BIZ-34, BR-LEGAL-19, BR17-11/12/13, PAY-01/03/11/12
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TourServiceImplTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock private TourRepository tourRepository;
    @Mock private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Mock private DatTourRepository datTourRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private DatPhongRepository datPhongRepository;
    @Mock private SoKhachRepository soKhachRepository;
    @Mock private GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock private NhatKyThongBaoRepository nhatKyThongBaoRepository;
    @Mock private DanhGiaRepository danhGiaRepository;
    @Mock private ThanhToanRepository thanhToanRepository;
    @Mock private ThanhToanFactory thanhToanFactory;
    @Spy private TourMapper tourMapper = new TourMapper();
    @Mock private AuditLogService auditLogService;
    @Mock private BookingEmailService bookingEmailService;
    @Mock private FolioService folioService;

    @InjectMocks private TourServiceImpl service;

    private NguoiDung khach;
    private NguoiDung hdv;
    private Tour tour;
    private LichKhoiHanhTour lich;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tourMapper, "datPhongRepository", datPhongRepository);
        ReflectionTestUtils.setField(tourMapper, "datTourRepository", datTourRepository);

        khach = NguoiDung.builder().email("khach@test.vn").fullName("Khách A").status(UserStatus.ACTIVE).build();
        khach.setId("user-1");
        hdv = NguoiDung.builder().email("hdv@test.vn").fullName("HDV B").phone("0900000000").status(UserStatus.ACTIVE).build();
        hdv.setId("guide-1");

        tour = Tour.builder().code("CL-01").name("Cù Lao Chàm").pricePerPerson(new BigDecimal("1290000"))
                .minParticipants(1).isActive(true).safetyWarning("Mặc áo phao").insuranceInfo("Bảo hiểm 100tr").build();
        tour.setId("tour-1");
        lich = LichKhoiHanhTour.builder().tour(tour)
                .departureDate(LocalDate.now(VN).plusDays(5)).departureTime(LocalTime.of(8, 0))
                .capacity(10).bookedSeats(2).guide(hdv).status(DepartureStatus.SCHEDULED).build();
        lich.setId("lich-1");

        when(nguoiDungRepository.findByEmail("khach@test.vn")).thenReturn(Optional.of(khach));
        when(lichKhoiHanhRepository.findById("lich-1")).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findByIdForUpdate("lich-1")).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.reserveSeats(eq("lich-1"), anyInt())).thenReturn(1);
        when(datTourRepository.saveAndFlush(any(DatTour.class))).thenAnswer(inv -> inv.getArgument(0));
        when(thanhToanFactory.taoHoacLayChoDatTour(any())).thenReturn(new ThanhToan());
        when(thanhToanFactory.toResponse(any())).thenReturn(ThanhToanResponse.builder().build());
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    // ───────────────────────── UC16 — Đặt tour ─────────────────────────

    @Test
    void datTour_hopLe_taoBookingPendingKemQrVaTruChoNguyenTu() {
        DatTourResponse res = service.datTour(request(2), "khach@test.vn");

        ArgumentCaptor<DatTour> saved = ArgumentCaptor.forClass(DatTour.class);
        verify(datTourRepository).saveAndFlush(saved.capture());
        DatTour dt = saved.getValue();
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(dt.getBookingCode()).matches("TOUR-\\d{8}-[0-9A-F]{6}").hasSize(20);
        assertThat(dt.getParticipants()).hasSize(2);
        assertThat(dt.getParticipants().get(0).getSortOrder()).isEqualTo(1);
        assertThat(dt.getContactEmail()).isEqualTo("khach@test.vn");
        verify(lichKhoiHanhRepository).reserveSeats("lich-1", 2);
        assertThat(res.getPayment()).isNotNull();
        assertThat(res.getTotalAmount()).isEqualByComparingTo("2580000");
    }

    @Test
    void datTour_taiKhoanChuaXacThucEmail_bi403() {
        khach.setStatus(UserStatus.PENDING_VERIFICATION);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.FORBIDDEN);
        verify(lichKhoiHanhRepository, never()).reserveSeats(anyString(), anyInt());
    }

    @Test
    void datTour_onlineKhongCoEmail_bi400() {
        DatTourRequest req = request(1);
        req.setContactEmail("  ");

        assertStatus(() -> service.datTour(req, null), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_tourNgungBan_bi400() {
        tour.setIsActive(false);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_lichKhongConNhanKhach_bi409() {
        lich.setStatus(DepartureStatus.FULL);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.CONFLICT);
    }

    @Test
    void datTour_khoiHanhTrongVong2Gio_bi400() {
        LocalDateTime sau1Gio = LocalDateTime.now(VN).plusHours(1);
        lich.setDepartureDate(sau1Gio.toLocalDate());
        lich.setDepartureTime(sau1Gio.toLocalTime());

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_daCoBookingChoCungLich_bi409() {
        when(datTourRepository.existsByNguoiDung_IdAndLichKhoiHanh_IdAndStatusIn(eq("user-1"), eq("lich-1"), any()))
                .thenReturn(true);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.CONFLICT);
    }

    @Test
    void datTour_soNguoiThamGiaKhongKhopDanhSach_bi400() {
        DatTourRequest req = request(2);
        req.setParticipants(List.of(participant("Một", true)));

        assertStatus(() -> service.datTour(req, "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_haiNguoiCungDanhDauNguoiDat_bi400() {
        DatTourRequest req = request(2);
        req.setParticipants(List.of(participant("Một", true), participant("Hai", true)));

        assertStatus(() -> service.datTour(req, "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_itHonSoNguoiToiThieu_bi400() {
        tour.setMinParticipants(3);

        assertStatus(() -> service.datTour(request(2), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_vuotSoChoConLai_bi409VaKhongTruCho() {
        lich.setBookedSeats(9);   // còn 1 chỗ

        assertStatus(() -> service.datTour(request(2), "khach@test.vn"), HttpStatus.CONFLICT);
        verify(lichKhoiHanhRepository, never()).reserveSeats(anyString(), anyInt());
    }

    @Test
    void datTour_thuaKhiTranhChoCuoi_bi409() {
        when(lichKhoiHanhRepository.reserveSeats("lich-1", 1)).thenReturn(0);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.CONFLICT);
        verify(datTourRepository, never()).saveAndFlush(any());
    }

    @Test
    void datTour_daCo2BookingChoThanhToan_bi409() {
        when(datTourRepository.countByContactEmailIgnoreCaseAndStatus("khach@test.vn", BookingStatus.PENDING)).thenReturn(2L);

        assertStatus(() -> service.datTour(request(1), "khach@test.vn"), HttpStatus.CONFLICT);
    }

    @Test
    void datTour_ghiNoVaoPhong_ghiDebitTourVaoFolioVaXacNhanNgay() {
        DatPhong datPhong = DatPhong.builder().bookingCode("BK-1").status(BookingStatus.CHECKED_IN).build();
        datPhong.setId("dp-1");
        SoKhach folio = SoKhach.builder().status(OpenClosedStatus.OPEN).build();
        folio.setId("folio-1");
        when(datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc("user-1", BookingStatus.CHECKED_IN))
                .thenReturn(Optional.of(datPhong));
        when(soKhachRepository.findByDatPhong_IdAndStatus("dp-1", OpenClosedStatus.OPEN)).thenReturn(Optional.of(folio));
        DatTourRequest req = request(2);
        req.setChargeToRoom(true);

        DatTourResponse res = service.datTour(req, "khach@test.vn");

        assertThat(res.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(res.getPayment()).isNull();
        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq("TOUR"), eq("DEBIT"),
                eq(new BigDecimal("2580000")), anyString(), eq(SourceRefType.TOUR_BOOKING.name()), any(), any(), any());
        verify(bookingEmailService).guiEmailDatTourThanhCong(any());
        verify(thanhToanFactory, never()).taoHoacLayChoDatTour(any());
    }

    @Test
    void datTour_ghiNoVaoPhongKhiKhongLuuTru_bi400() {
        when(datPhongRepository.findFirstByNguoiDung_IdAndStatusOrderByCheckInDateDesc("user-1", BookingStatus.CHECKED_IN))
                .thenReturn(Optional.empty());
        DatTourRequest req = request(1);
        req.setChargeToRoom(true);

        assertStatus(() -> service.datTour(req, "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void datTour_leTanDatHo_khongGanTaiKhoanNhanVienVaKhongCanEmail() {
        loginAs("staff-1", "RECEPTIONIST");
        DatTourRequest req = request(1);
        req.setContactEmail(null);
        req.setCustomerId(null);

        service.datTour(req, "letan@test.vn");

        ArgumentCaptor<DatTour> saved = ArgumentCaptor.forClass(DatTour.class);
        verify(datTourRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getNguoiDung()).isNull();
        verify(datTourRepository, never()).countByContactEmailIgnoreCaseAndStatus(any(), any());
    }

    // ───────────────────────── Admin xác nhận / hủy ─────────────────────────

    @Test
    void adminCapNhatTrangThai_khongChoDatCompleted() {
        assertStatus(() -> service.adminCapNhatTrangThai("dt-1", BookingStatus.COMPLETED), HttpStatus.BAD_REQUEST);
    }

    @Test
    void adminCapNhatTrangThai_xacNhanDonOnlineChuaThanhToan_bi400() {
        DatTour dt = booking(BookingStatus.PENDING);
        when(thanhToanRepository.existsByDatTour_IdAndStatus("dt-1", PaymentStatus.SUCCEEDED)).thenReturn(false);

        assertStatus(() -> service.adminCapNhatTrangThai("dt-1", BookingStatus.CONFIRMED), HttpStatus.BAD_REQUEST);
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void adminCapNhatTrangThai_huyDonPending_hoanChoVaVoHieuQr() {
        DatTour dt = booking(BookingStatus.PENDING);
        ThanhToan qr = new ThanhToan();
        qr.setStatus(PaymentStatus.INITIATED);
        when(thanhToanRepository.findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc("dt-1", PaymentStatus.INITIATED))
                .thenReturn(Optional.of(qr));

        DatTourResponse res = service.adminCapNhatTrangThai("dt-1", BookingStatus.CANCELLED);

        assertThat(res.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(dt.getCancelledAt()).isNotNull();
        verify(lichKhoiHanhRepository).releaseSeats("lich-1", 2);
        assertThat(qr.getStatus()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void adminCapNhatTrangThai_donDaXacNhanKhongDuocHuy() {
        booking(BookingStatus.CONFIRMED);

        assertStatus(() -> service.adminCapNhatTrangThai("dt-1", BookingStatus.CANCELLED), HttpStatus.BAD_REQUEST);
        verify(lichKhoiHanhRepository, never()).releaseSeats(anyString(), anyInt());
    }

    @Test
    void xacNhanDaThanhToan_donKhongConPending_khongLamGi() {
        booking(BookingStatus.CANCELLED);

        service.xacNhanDaThanhToan("dt-1");

        verify(bookingEmailService, never()).guiEmailDatTourThanhCong(any());
    }

    @Test
    void xacNhanDaThanhToan_donPending_chuyenConfirmedVaXepEmailLichTrinh() {
        DatTour dt = booking(BookingStatus.PENDING);

        service.xacNhanDaThanhToan("dt-1");

        assertThat(dt.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        ArgumentCaptor<NhatKyThongBao> mail = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository).save(mail.capture());
        assertThat(mail.getValue().getTemplateCode()).isEqualTo("TOUR_ITINERARY");
        assertThat(mail.getValue().getPayload()).contains("HDV B");
    }

    // ───────────────────────── UC17 — Điểm danh ─────────────────────────

    @Test
    void diemDanh_hdvKhongDuocPhanCong_bi403() {
        chuyenHomNay();
        DatTour dt = booking(BookingStatus.CONFIRMED);
        addParticipants(dt, 2);

        assertStatus(() -> service.diemDanhKhachThamGia("dt-1", "p-1", ParticipantAttendance.PRESENT, "khac@test.vn"),
                HttpStatus.FORBIDDEN);
    }

    @Test
    void diemDanh_chuaDenNgayKhoiHanh_bi409() {
        DatTour dt = booking(BookingStatus.CONFIRMED);   // lịch ở +5 ngày
        addParticipants(dt, 1);

        assertStatus(() -> service.diemDanhKhachThamGia("dt-1", "p-1", ParticipantAttendance.PRESENT, "hdv@test.vn"),
                HttpStatus.CONFLICT);
    }

    @Test
    void diemDanh_moiDiemDanh1TrongHaiNguoi_donVanConfirmed_diemDanhDuCoNguoiCoMat_donCompleted() {
        chuyenHomNay();
        DatTour dt = booking(BookingStatus.CONFIRMED);
        addParticipants(dt, 2);

        service.diemDanhKhachThamGia("dt-1", "p-1", ParticipantAttendance.PRESENT, "hdv@test.vn");
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.CONFIRMED);

        service.diemDanhKhachThamGia("dt-1", "p-2", ParticipantAttendance.ABSENT, "hdv@test.vn");
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.COMPLETED);
    }

    @Test
    void diemDanh_tatCaVangMat_donNoShow() {
        chuyenHomNay();
        DatTour dt = booking(BookingStatus.CONFIRMED);
        addParticipants(dt, 1);

        service.diemDanhKhachThamGia("dt-1", "p-1", ParticipantAttendance.ABSENT, "hdv@test.vn");

        assertThat(dt.getStatus()).isEqualTo(BookingStatus.NO_SHOW);
    }

    @Test
    void diemDanh_chuyenDaHuy_bi409() {
        chuyenHomNay();
        lich.setStatus(DepartureStatus.CANCELLED);
        DatTour dt = booking(BookingStatus.CONFIRMED);
        addParticipants(dt, 1);

        assertStatus(() -> service.diemDanhKhachThamGia("dt-1", "p-1", ParticipantAttendance.PRESENT, "hdv@test.vn"),
                HttpStatus.CONFLICT);
    }

    @Test
    void ghiChuDiemDanh_qua500KyTu_bi400() {
        chuyenHomNay();
        booking(BookingStatus.CONFIRMED);

        assertStatus(() -> service.capNhatGhiChuDiemDanh("dt-1", "x".repeat(501), "hdv@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void dongDanhSach_conDonChuaDiemDanh_bi409KemDanhSachId() {
        chuyenHomNay();
        DatTour chua = booking(BookingStatus.CONFIRMED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(chua));

        assertThatThrownBy(() -> service.dongDanhSachDiemDanh("lich-1", "hdv@test.vn"))
                .isInstanceOfSatisfying(CommonException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getData()).isEqualTo(List.of("dt-1"));
                });
    }

    @Test
    void dongDanhSach_khongCoKhachCoMat_bi409() {
        chuyenHomNay();
        DatTour vang = booking(BookingStatus.NO_SHOW);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(vang));

        assertStatus(() -> service.dongDanhSachDiemDanh("lich-1", "hdv@test.vn"), HttpStatus.CONFLICT);
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    void dongDanhSach_hopLe_chuyenDepartedGhiGioThucTeVaAudit() {
        chuyenHomNay();
        DatTour coMat = booking(BookingStatus.COMPLETED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(coMat));

        service.dongDanhSachDiemDanh("lich-1", "hdv@test.vn");

        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        assertThat(lich.getActualDepartureAt()).isNotNull();
        verify(auditLogService).log(eq(AuditAction.TOUR_ATTENDANCE_CLOSED), anyString(), eq("lich-1"), eq("coMat=1;vangMat=0"));
    }

    @Test
    void hoanThanhChuyenDi_chuaDongDiemDanh_bi409() {
        chuyenHomNay();

        assertStatus(() -> service.hoanThanhChuyenDi("lich-1", "hdv@test.vn"), HttpStatus.CONFLICT);
    }

    @Test
    void hoanThanhChuyenDi_hopLe_chiMoiDanhGiaDonCoMat() {
        chuyenHomNay();
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(LocalDateTime.now(VN));
        DatTour coMat = booking(BookingStatus.COMPLETED);
        coMat.setNguoiDung(khach);
        DatTour vang = DatTour.builder().lichKhoiHanh(lich).nguoiDung(khach).status(BookingStatus.NO_SHOW)
                .unitPrice(BigDecimal.ONE).numParticipants(1).build();
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(coMat, vang));

        service.hoanThanhChuyenDi("lich-1", "hdv@test.vn");

        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.COMPLETED);
        ArgumentCaptor<NhatKyThongBao> mail = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository, times(1)).save(mail.capture());
        assertThat(mail.getValue().getTemplateCode()).isEqualTo("TOUR_REVIEW_INVITE");
    }

    @Test
    void tuDongDongDiemDanh_quaHanCoKhachCoMat_ghiVangChoNguoiChuaDiemDanh() {
        chuyenQuaHan();
        DatTour dt = booking(BookingStatus.CONFIRMED);
        addParticipants(dt, 2);
        dt.getParticipants().get(0).setAttendanceStatus(ParticipantAttendance.PRESENT);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(dt));

        boolean closed = service.tuDongDongDiemDanh("lich-1");

        assertThat(closed).isTrue();
        assertThat(dt.getParticipants().get(1).getAttendanceStatus()).isEqualTo(ParticipantAttendance.ABSENT);
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.COMPLETED);
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.DEPARTED);
        verify(auditLogService).logAs(eq(null), eq("SYSTEM"), eq(AuditAction.TOUR_ATTENDANCE_AUTO_CLOSED), anyString(),
                eq("lich-1"), anyString());
    }

    @Test
    void tuDongDongDiemDanh_quaHanKhongAiCoMat_giuNguyenChoAdminHuy() {
        chuyenQuaHan();
        DatTour dt = booking(BookingStatus.CONFIRMED);
        when(datTourRepository.findByLichKhoiHanhExcludingStatuses(eq("lich-1"), any())).thenReturn(List.of(dt));

        assertThat(service.tuDongDongDiemDanh("lich-1")).isFalse();
        assertThat(lich.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
        assertThat(dt.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    // ───────────────────────── helpers ─────────────────────────

    private DatTourRequest request(int soNguoi) {
        DatTourRequest req = new DatTourRequest();
        req.setLichKhoiHanhId("lich-1");
        req.setNumParticipants(soNguoi);
        req.setContactName(" Khách A ");
        req.setContactEmail("Khach@Test.vn");
        req.setContactPhone("0912345678");
        List<KhachThamGiaTourRequest> ds = new ArrayList<>();
        for (int i = 0; i < soNguoi; i++) {
            ds.add(participant("Người " + (i + 1), i == 0));
        }
        req.setParticipants(ds);
        return req;
    }

    private static KhachThamGiaTourRequest participant(String name, boolean booker) {
        KhachThamGiaTourRequest k = new KhachThamGiaTourRequest();
        k.setFullName(name);
        k.setIsBooker(booker);
        return k;
    }

    private DatTour booking(BookingStatus status) {
        DatTour dt = DatTour.builder().bookingCode("TOUR-20261101-ABC123").lichKhoiHanh(lich)
                .contactEmail("khach@test.vn").numParticipants(2).unitPrice(new BigDecimal("1290000"))
                .status(status).build();
        dt.setId("dt-1");
        when(datTourRepository.findById("dt-1")).thenReturn(Optional.of(dt));
        return dt;
    }

    private static void addParticipants(DatTour dt, int n) {
        for (int i = 1; i <= n; i++) {
            KhachThamGiaTour k = KhachThamGiaTour.builder().datTour(dt).sortOrder(i).fullName("K" + i).build();
            k.setId("p-" + i);
            dt.getParticipants().add(k);
        }
    }

    /** Chuyến hôm nay, chưa nhập giờ → hạn điểm danh 23:59:59 hôm nay: đã tới ngày và chưa quá hạn. */
    private void chuyenHomNay() {
        lich.setDepartureDate(LocalDate.now(VN));
        lich.setDepartureTime(null);
    }

    private void chuyenQuaHan() {
        lich.setDepartureDate(LocalDate.now(VN).minusDays(1));
        lich.setDepartureTime(LocalTime.of(8, 0));
    }

    private static void loginAs(String id, String role) {
        CustomUserDetails user = new CustomUserDetails(id, id + "@test.vn", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
