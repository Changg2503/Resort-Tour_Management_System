package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.AnhTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Tour;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.TourRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC04 (master data tour) · quản lý lịch khởi hành — Module 4
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-08, BR-BIZ-09, BR-LEGAL-16, BR-LEGAL-19, BR17-5
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminTourServiceImplTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock private TourRepository tourRepository;
    @Mock private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Mock private DatTourRepository datTourRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Spy private TourMapper tourMapper = new TourMapper();

    @InjectMocks private AdminTourServiceImpl service;

    private Tour tour;
    private LichKhoiHanhTour lich;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tourMapper, "datTourRepository", datTourRepository);
        tour = Tour.builder().code("CL-01").name("Cù Lao Chàm").safetyWarning("Áo phao").insuranceInfo("BH").build();
        tour.setId("tour-1");
        tour.getImages().add(AnhTour.builder().tour(tour).imageUrl("a.jpg").sortOrder(0).build());
        lich = LichKhoiHanhTour.builder().tour(tour).departureDate(LocalDate.now(VN).plusDays(10))
                .departureTime(LocalTime.of(8, 0)).capacity(10).bookedSeats(4).status(DepartureStatus.SCHEDULED).build();
        lich.setId("lich-1");
        when(tourRepository.findById("tour-1")).thenReturn(Optional.of(tour));
        when(lichKhoiHanhRepository.findById("lich-1")).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findByIdForUpdate("lich-1")).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findAllByTourForAdmin(any())).thenReturn(List.of());
    }

    // ───────────────────────── Tour ─────────────────────────

    @Test
    void taoTour_maTrung_khongPhanBietHoaThuong_bi409() {
        when(tourRepository.existsByCodeIgnoreCase("CL-02")).thenReturn(true);

        assertStatus(() -> service.taoTour(tourRequest(" cl-02 ", List.of("x.jpg"))), HttpStatus.CONFLICT);
        verify(tourRepository, never()).save(any());
    }

    @Test
    void taoTour_moBanMaChuaCoAnh_bi400() {
        assertStatus(() -> service.taoTour(tourRequest("CL-02", List.of())), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoTour_moBanThieuCanhBaoAnToan_bi400() {
        TourRequest req = tourRequest("CL-02", List.of("x.jpg"));
        req.setSafetyWarning("   ");

        assertStatus(() -> service.taoTour(req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoTour_chiNhapViDoMaThieuKinhDo_bi400() {
        TourRequest req = tourRequest("CL-02", List.of("x.jpg"));
        req.setLatitude(new BigDecimal("15.95"));

        assertStatus(() -> service.taoTour(req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoTour_banNhapKhongMoBan_duocLuuDuChuaCoAnh() {
        TourRequest req = tourRequest("cl-02", List.of());
        req.setIsActive(false);

        TourResponse res = service.taoTour(req);

        ArgumentCaptor<Tour> saved = ArgumentCaptor.forClass(Tour.class);
        verify(tourRepository).save(saved.capture());
        assertThat(saved.getValue().getCode()).isEqualTo("CL-02");
        assertThat(saved.getValue().getIsActive()).isFalse();
        assertThat(res.getActiveBookings()).isZero();
    }

    @Test
    void taoTour_anhDuocTrimBoTrungVaGiuThuTu() {
        service.taoTour(tourRequest("CL-02", List.of(" b.jpg ", "a.jpg", "b.jpg", "  ")));

        ArgumentCaptor<Tour> saved = ArgumentCaptor.forClass(Tour.class);
        verify(tourRepository).save(saved.capture());
        assertThat(saved.getValue().getImages()).extracting(AnhTour::getImageUrl).containsExactly("b.jpg", "a.jpg");
        assertThat(saved.getValue().getImages()).extracting(AnhTour::getSortOrder).containsExactly(0, 1);
    }

    @Test
    void xoaTour_conBookingHieuLuc_bi409() {
        when(datTourRepository.existsByLichKhoiHanh_Tour_IdAndStatusIn(eq("tour-1"), anyList())).thenReturn(true);

        assertStatus(() -> service.xoaTour("tour-1"), HttpStatus.CONFLICT);
        verify(tourRepository, never()).delete(any());
    }

    @Test
    void xoaTour_daCoLichSuBooking_bi409() {
        when(datTourRepository.existsByLichKhoiHanh_Tour_Id("tour-1")).thenReturn(true);

        assertStatus(() -> service.xoaTour("tour-1"), HttpStatus.CONFLICT);
    }

    @Test
    void xoaTour_chuaCoBooking_xoaLichRoiXoaTour() {
        service.xoaTour("tour-1");

        verify(lichKhoiHanhRepository).deleteAll(List.of());
        verify(tourRepository).delete(tour);
    }

    @Test
    void capNhatTrangThaiBan_moBanTourChuaDuDieuKien_bi400() {
        tour.getImages().clear();

        assertStatus(() -> service.capNhatTrangThaiBan("tour-1", true), HttpStatus.BAD_REQUEST);
    }

    // ───────────────────────── Lịch khởi hành ─────────────────────────

    @Test
    void taoLich_ngayQuaKhu_bi400() {
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN).minusDays(1), LocalTime.of(8, 0), 10);

        assertStatus(() -> service.taoLichKhoiHanh("tour-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoLich_ngayHomNay_bi400() {
        // Ngày khởi hành phải LỚN HƠN ngày hiện tại — kể cả giờ còn ở tương lai (23:59 hôm nay) cũng không được
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN), LocalTime.of(23, 59), 10);

        assertStatus(() -> service.taoLichKhoiHanh("tour-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoLich_ngayMai_hopLe() {
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN).plusDays(1), LocalTime.of(0, 30), 10);

        LichKhoiHanhResponse res = service.taoLichKhoiHanh("tour-1", req);

        assertThat(res.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    void capNhatLich_doiSangNgayHomNay_bi400() {
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN), LocalTime.of(23, 59), 10);

        assertStatus(() -> service.capNhatLichKhoiHanh("lich-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoLich_trungNgayGio_bi409() {
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN).plusDays(3), LocalTime.of(8, 0), 10);
        when(lichKhoiHanhRepository.existsByTour_IdAndDepartureDateAndDepartureTime("tour-1", req.getDepartureDate(),
                req.getDepartureTime())).thenReturn(true);

        assertStatus(() -> service.taoLichKhoiHanh("tour-1", req), HttpStatus.CONFLICT);
    }

    @Test
    void taoLich_phanCongTaiKhoanKhongPhaiHdv_bi400() {
        NguoiDung leTan = NguoiDung.builder().email("lt@test.vn").status(UserStatus.ACTIVE)
                .roles(Set.of(VaiTro.builder().code("RECEPTIONIST").build())).build();
        when(nguoiDungRepository.findById("u-lt")).thenReturn(Optional.of(leTan));
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN).plusDays(3), LocalTime.of(8, 0), 10);
        req.setGuideId("u-lt");

        assertStatus(() -> service.taoLichKhoiHanh("tour-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taoLich_hopLe_scheduledVaChuaBanCho() {
        NguoiDung hdv = NguoiDung.builder().email("hdv@test.vn").fullName("HDV").status(UserStatus.ACTIVE)
                .roles(Set.of(VaiTro.builder().code("TOUR_GUIDE").build())).build();
        hdv.setId("u-hdv");
        when(nguoiDungRepository.findById("u-hdv")).thenReturn(Optional.of(hdv));
        LichKhoiHanhRequest req = lichRequest(LocalDate.now(VN).plusDays(3), LocalTime.of(8, 0), 12);
        req.setGuideId("u-hdv");

        LichKhoiHanhResponse res = service.taoLichKhoiHanh("tour-1", req);

        assertThat(res.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
        assertThat(res.getBookedSeats()).isZero();
        assertThat(res.getAvailableSlots()).isEqualTo(12);
        assertThat(res.getGuideName()).isEqualTo("HDV");
    }

    @Test
    void capNhatLich_sucChuaNhoHonSoChoDaBan_bi400() {
        LichKhoiHanhRequest req = lichRequest(lich.getDepartureDate(), lich.getDepartureTime(), 3);

        assertStatus(() -> service.capNhatLichKhoiHanh("lich-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void capNhatLich_sucChuaBangSoChoDaBan_tuChuyenFull() {
        LichKhoiHanhRequest req = lichRequest(lich.getDepartureDate(), lich.getDepartureTime(), 4);

        LichKhoiHanhResponse res = service.capNhatLichKhoiHanh("lich-1", req);

        assertThat(res.getStatus()).isEqualTo(DepartureStatus.FULL);
    }

    @Test
    void capNhatLich_adminKhongDuocTuChuyenDeparted_bi400() {
        LichKhoiHanhRequest req = lichRequest(lich.getDepartureDate(), lich.getDepartureTime(), 10);
        req.setStatus(DepartureStatus.DEPARTED);

        assertStatus(() -> service.capNhatLichKhoiHanh("lich-1", req), HttpStatus.BAD_REQUEST);
    }

    @Test
    void capNhatLich_huyLichConBookingHieuLuc_bi409() {
        when(datTourRepository.existsByLichKhoiHanh_IdAndStatusIn(eq("lich-1"), anyList())).thenReturn(true);
        LichKhoiHanhRequest req = lichRequest(lich.getDepartureDate(), lich.getDepartureTime(), 10);
        req.setStatus(DepartureStatus.CANCELLED);

        assertStatus(() -> service.capNhatLichKhoiHanh("lich-1", req), HttpStatus.CONFLICT);
    }

    @Test
    void capNhatLich_doiNgayKhiDaCoKhach_bi409() {
        when(datTourRepository.existsByLichKhoiHanh_IdAndStatusIn(eq("lich-1"), anyList())).thenReturn(true);
        LichKhoiHanhRequest req = lichRequest(lich.getDepartureDate().plusDays(1), lich.getDepartureTime(), 10);

        assertStatus(() -> service.capNhatLichKhoiHanh("lich-1", req), HttpStatus.CONFLICT);
    }

    @Test
    void xoaLich_daCoBooking_bi409() {
        when(datTourRepository.existsByLichKhoiHanh_Id("lich-1")).thenReturn(true);

        assertStatus(() -> service.xoaLichKhoiHanh("lich-1"), HttpStatus.CONFLICT);
        verify(lichKhoiHanhRepository, never()).delete(any());
    }

    // ───────────────────────── helpers ─────────────────────────

    private static TourRequest tourRequest(String code, List<String> images) {
        TourRequest r = new TourRequest();
        r.setCode(code);
        r.setName(" Tour mới ");
        r.setDurationHours(new BigDecimal("6"));
        r.setPricePerPerson(new BigDecimal("990000"));
        r.setMinParticipants(1);
        r.setSafetyWarning("Mặc áo phao");
        r.setInsuranceInfo("Bảo hiểm du lịch");
        r.setImages(new java.util.ArrayList<>(images));
        return r;
    }

    private static LichKhoiHanhRequest lichRequest(LocalDate date, LocalTime time, int capacity) {
        LichKhoiHanhRequest r = new LichKhoiHanhRequest();
        r.setDepartureDate(date);
        r.setDepartureTime(time);
        r.setCapacity(capacity);
        return r;
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
