package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.response.DanhGiaResponse;
import com.dev.backend.entity.DanhGia;
import com.dev.backend.entity.DatTour;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyThongBao;
import com.dev.backend.entity.Tour;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DanhGiaRepository;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.NhatKyThongBaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC18 Gửi đánh giá · UC19 Kiểm duyệt đánh giá — Module 4
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-35, BR-BIZ-36, BR-BIZ-37, BR-BIZ-38
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DanhGiaServiceImplTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock private DanhGiaRepository danhGiaRepository;
    @Mock private DatTourRepository datTourRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private NhatKyThongBaoRepository nhatKyThongBaoRepository;

    @InjectMocks private DanhGiaServiceImpl service;

    private NguoiDung khach;
    private LichKhoiHanhTour lich;
    private DatTour datTour;

    @BeforeEach
    void setUp() {
        khach = NguoiDung.builder().email("khach@test.vn").fullName("Khách A").status(UserStatus.ACTIVE).build();
        khach.setId("user-1");
        Tour tour = Tour.builder().code("CL-01").name("Cù Lao Chàm").build();
        tour.setId("tour-1");
        lich = LichKhoiHanhTour.builder().tour(tour).departureDate(LocalDate.now(VN).minusDays(3))
                .status(DepartureStatus.COMPLETED).build();
        datTour = DatTour.builder().bookingCode("TOUR-1").lichKhoiHanh(lich).nguoiDung(khach)
                .status(BookingStatus.COMPLETED).build();
        datTour.setId("dt-1");
        when(nguoiDungRepository.findByEmail("khach@test.vn")).thenReturn(Optional.of(khach));
        when(datTourRepository.findById("dt-1")).thenReturn(Optional.of(datTour));
        when(danhGiaRepository.save(any(DanhGia.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void guiDanhGia_khongPhaiChuBooking_bi403() {
        NguoiDung nguoiKhac = NguoiDung.builder().email("khac@test.vn").build();
        nguoiKhac.setId("user-2");
        when(nguoiDungRepository.findByEmail("khac@test.vn")).thenReturn(Optional.of(nguoiKhac));

        assertStatus(() -> service.guiDanhGia(request(5, "Tốt"), "khac@test.vn"), HttpStatus.FORBIDDEN);
    }

    @Test
    void guiDanhGia_khachVangMat_bi400() {
        datTour.setStatus(BookingStatus.NO_SHOW);

        assertStatus(() -> service.guiDanhGia(request(5, null), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void guiDanhGia_hdvChuaKetThucChuyen_bi400() {
        lich.setStatus(DepartureStatus.DEPARTED);

        assertStatus(() -> service.guiDanhGia(request(5, null), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void guiDanhGia_qua30NgaySauNgayTour_bi400() {
        lich.setDepartureDate(LocalDate.now(VN).minusDays(31));

        assertStatus(() -> service.guiDanhGia(request(4, null), "khach@test.vn"), HttpStatus.BAD_REQUEST);
    }

    @Test
    void guiDanhGia_dungNgayThu30_vanDuocGui() {
        lich.setDepartureDate(LocalDate.now(VN).minusDays(30));

        DanhGiaResponse res = service.guiDanhGia(request(4, null), "khach@test.vn");

        assertThat(res.getRating()).isEqualTo(4);
    }

    @Test
    void guiDanhGia_daDanhGiaBookingNay_bi409() {
        when(danhGiaRepository.existsByTargetTypeAndTargetIdAndNguoiDung_Id(ReviewTargetType.TOUR, "dt-1", "user-1"))
                .thenReturn(true);

        assertStatus(() -> service.guiDanhGia(request(5, null), "khach@test.vn"), HttpStatus.CONFLICT);
        verify(danhGiaRepository, never()).save(any());
    }

    @Test
    void guiDanhGia_hopLe_anChoDuyetVaBaoAdminManager() {
        NguoiDung admin = NguoiDung.builder().email("admin@test.vn").build();
        NguoiDung manager = NguoiDung.builder().email("manager@test.vn").build();
        when(nguoiDungRepository.findByRoleCodeAndStatus("ADMIN", UserStatus.ACTIVE)).thenReturn(List.of(admin));
        when(nguoiDungRepository.findByRoleCodeAndStatus("MANAGER", UserStatus.ACTIVE)).thenReturn(List.of(manager));

        DanhGiaResponse res = service.guiDanhGia(request(5, "  Rất vui  "), "khach@test.vn");

        ArgumentCaptor<DanhGia> saved = ArgumentCaptor.forClass(DanhGia.class);
        verify(danhGiaRepository).save(saved.capture());
        assertThat(saved.getValue().getIsVisible()).isFalse();
        assertThat(saved.getValue().getComment()).isEqualTo("Rất vui");
        assertThat(res.getStatus()).isEqualTo("PENDING_MODERATION");
        ArgumentCaptor<NhatKyThongBao> mails = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository, times(2)).save(mails.capture());
        assertThat(mails.getAllValues()).extracting(NhatKyThongBao::getRecipient)
                .containsExactlyInAnyOrder("admin@test.vn", "manager@test.vn");
        assertThat(mails.getAllValues()).allMatch(m -> "REVIEW_PENDING_MODERATION".equals(m.getTemplateCode()));
    }

    @Test
    void guiDanhGia_binhLuanRong_luuNull() {
        service.guiDanhGia(request(3, "   "), "khach@test.vn");

        ArgumentCaptor<DanhGia> saved = ArgumentCaptor.forClass(DanhGia.class);
        verify(danhGiaRepository).save(saved.capture());
        assertThat(saved.getValue().getComment()).isNull();
    }

    @Test
    void danhSachAdmin_trangThaiKhongHopLe_bi400() {
        assertStatus(() -> service.getDanhSachAdmin("abc", 0, 10), HttpStatus.BAD_REQUEST);
    }

    @Test
    void danhSachAdmin_kichThuocTrangToiDa50_vaChuanHoaTrangThai() {
        when(danhGiaRepository.findTourReviewsForAdmin(eq("HIDDEN"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        var res = service.getDanhSachAdmin(" hidden ", -1, 500);

        ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
        verify(danhGiaRepository).findTourReviewsForAdmin(eq("HIDDEN"), page.capture());
        assertThat(page.getValue()).isEqualTo(PageRequest.of(0, 50));
        assertThat(res.getSize()).isEqualTo(50);
    }

    @Test
    void danhGiaCongKhai_chiLayTrangThaiDaDuyet_vaAnEmailNguoiViet() {
        DanhGia dg = DanhGia.builder().nguoiDung(khach).targetType(ReviewTargetType.TOUR).targetId("dt-1")
                .rating(5).isVisible(true).moderatedAt(LocalDateTime.now()).build();
        Page<DanhGia> page = new PageImpl<>(List.of(dg));
        when(danhGiaRepository.findPublicTourReviews(eq("tour-1"), any(Pageable.class))).thenReturn(page);
        when(datTourRepository.findAllById(any())).thenReturn(List.of(datTour));

        var res = service.getDanhGiaTour("tour-1", 0, 10);

        assertThat(res.getData()).hasSize(1);
        assertThat(res.getData().get(0).getReviewerEmail()).isNull();
        assertThat(res.getData().get(0).getBookingCode()).isNull();
        assertThat(res.getData().get(0).getTourName()).isEqualTo("Cù Lao Chàm");
    }

    @Test
    void duyetDanhGia_an_trangThaiHidden_duyet_trangThaiApproved() {
        NguoiDung admin = NguoiDung.builder().email("admin@test.vn").fullName("Admin").build();
        when(nguoiDungRepository.findByEmail("admin@test.vn")).thenReturn(Optional.of(admin));
        DanhGia dg = DanhGia.builder().nguoiDung(khach).targetType(ReviewTargetType.TOUR).targetId("dt-1")
                .rating(2).isVisible(false).build();
        when(danhGiaRepository.findById("dg-1")).thenReturn(Optional.of(dg));

        assertThat(service.duyetDanhGia("dg-1", false, "admin@test.vn").getStatus()).isEqualTo("HIDDEN");
        assertThat(dg.getModeratedBy()).isSameAs(admin);
        assertThat(service.duyetDanhGia("dg-1", true, "admin@test.vn").getStatus()).isEqualTo("APPROVED");
    }

    @Test
    void trangThaiDanhGia_chuaDuyetLaPending() {
        DanhGia dg = DanhGia.builder().isVisible(false).build();

        assertThat(DanhGiaServiceImpl.statusOf(dg)).isEqualTo("PENDING_MODERATION");
    }

    private static DanhGiaRequest request(int rating, String comment) {
        DanhGiaRequest r = new DanhGiaRequest();
        r.setDatTourId("dt-1");
        r.setRating(rating);
        r.setComment(comment);
        return r;
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
