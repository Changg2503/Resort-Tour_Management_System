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
import org.assertj.core.api.ThrowableAssert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC18 gửi đánh giá (BR-BIZ-35/36/37/38) và UC19 kiểm duyệt. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DanhGiaServiceImplTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String EMAIL = "khach@example.com";

    @Mock
    private DanhGiaRepository danhGiaRepository;
    @Mock
    private DatTourRepository datTourRepository;
    @Mock
    private NguoiDungRepository nguoiDungRepository;
    @Mock
    private NhatKyThongBaoRepository nhatKyThongBaoRepository;

    @InjectMocks
    private DanhGiaServiceImpl service;

    private NguoiDung customer;
    private DatTour booking;
    private LichKhoiHanhTour departure;

    @BeforeEach
    void setUp() {
        customer = user("user-1", EMAIL);
        Tour tour = Tour.builder().code("DANANG").name("Đà Nẵng").build();
        tour.setId("tour-1");
        departure = LichKhoiHanhTour.builder().tour(tour).departureDate(LocalDate.now(VN_ZONE).minusDays(1))
                .status(DepartureStatus.COMPLETED).build();
        booking = DatTour.builder().bookingCode("TOUR-1").lichKhoiHanh(departure).nguoiDung(customer).status(BookingStatus.COMPLETED).build();
        booking.setId("booking-1");
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(customer));
        when(datTourRepository.findById("booking-1")).thenReturn(Optional.of(booking));
        when(danhGiaRepository.save(any(DanhGia.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("BR-BIZ-37: review mới chưa hiển thị public, chờ duyệt; báo cho từng Admin / Manager")
    void guiDanhGia_hopLe_choDuyet() {
        when(nguoiDungRepository.findByRoleCodeAndStatus("ADMIN", UserStatus.ACTIVE)).thenReturn(List.of(user("a", "admin@example.com")));
        when(nguoiDungRepository.findByRoleCodeAndStatus("MANAGER", UserStatus.ACTIVE)).thenReturn(List.of(user("m", "manager@example.com")));

        DanhGiaResponse response = service.guiDanhGia(request(5, "  Rất tuyệt  "), EMAIL);

        assertThat(response.getStatus()).isEqualTo(DanhGiaServiceImpl.STATUS_PENDING);
        assertThat(response.getIsVisible()).isFalse();
        assertThat(response.getComment()).isEqualTo("Rất tuyệt");
        assertThat(response.getTourName()).isEqualTo("Đà Nẵng");
        ArgumentCaptor<NhatKyThongBao> notification = ArgumentCaptor.forClass(NhatKyThongBao.class);
        verify(nhatKyThongBaoRepository, times(2)).save(notification.capture());
        assertThat(notification.getAllValues()).extracting(NhatKyThongBao::getRecipient)
                .containsExactly("admin@example.com", "manager@example.com");
    }

    @Test
    @DisplayName("Nội dung chỉ có khoảng trắng: lưu null")
    void guiDanhGia_nhanXetRong_luuNull() {
        assertThat(service.guiDanhGia(request(4, "   "), EMAIL).getComment()).isNull();
    }

    @Test
    @DisplayName("Booking không tồn tại: 404")
    void guiDanhGia_bookingKhongTonTai_404() {
        DanhGiaRequest request = request(5, null);
        request.setDatTourId("x");
        when(datTourRepository.findById("x")).thenReturn(Optional.empty());

        assertStatus(() -> service.guiDanhGia(request, EMAIL), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Đánh giá booking của người khác hoặc của khách vãng lai: 403")
    void guiDanhGia_khongPhaiChuBooking_403() {
        booking.setNguoiDung(user("user-2", "khac@example.com"));
        assertStatus(() -> service.guiDanhGia(request(5, null), EMAIL), HttpStatus.FORBIDDEN);

        booking.setNguoiDung(null);
        assertStatus(() -> service.guiDanhGia(request(5, null), EMAIL), HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("BR-BIZ-35: khách vắng mặt, hoặc HDV chưa kết thúc tour: chưa được đánh giá")
    void guiDanhGia_tourChuaHoanThanh_400() {
        booking.setStatus(BookingStatus.NO_SHOW);
        assertStatus(() -> service.guiDanhGia(request(5, null), EMAIL), HttpStatus.BAD_REQUEST);

        booking.setStatus(BookingStatus.COMPLETED);
        departure.setStatus(DepartureStatus.DEPARTED);
        assertStatus(() -> service.guiDanhGia(request(5, null), EMAIL), HttpStatus.BAD_REQUEST);
        verify(danhGiaRepository, never()).save(any());
    }

    @Test
    @DisplayName("BR-BIZ-38: đúng ngày thứ 30 vẫn được gửi; sang ngày thứ 31 thì hết hạn")
    void guiDanhGia_thoiHan30Ngay() {
        departure.setDepartureDate(LocalDate.now(VN_ZONE).minusDays(30));
        assertThat(service.guiDanhGia(request(5, null), EMAIL)).isNotNull();

        departure.setDepartureDate(LocalDate.now(VN_ZONE).minusDays(31));
        assertThatThrownBy(() -> service.guiDanhGia(request(5, null), EMAIL))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("hết thời hạn");
    }

    @Test
    @DisplayName("BR-BIZ-36: mỗi booking chỉ 1 đánh giá: 409")
    void guiDanhGia_daDanhGia_409() {
        when(danhGiaRepository.existsByTargetTypeAndTargetIdAndNguoiDung_Id(ReviewTargetType.TOUR, "booking-1", "user-1")).thenReturn(true);

        assertStatus(() -> service.guiDanhGia(request(5, null), EMAIL), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("UC19: duyệt -> APPROVED hiển thị public; ẩn -> HIDDEN; lưu người duyệt")
    void duyetDanhGia() {
        DanhGia review = DanhGia.builder().nguoiDung(customer).targetType(ReviewTargetType.TOUR).targetId("booking-1").rating(5).isVisible(false).build();
        when(danhGiaRepository.findById("review-1")).thenReturn(Optional.of(review));
        when(nguoiDungRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(user("admin", "admin@example.com")));

        DanhGiaResponse approved = service.duyetDanhGia("review-1", true, "admin@example.com");
        assertThat(approved.getStatus()).isEqualTo(DanhGiaServiceImpl.STATUS_APPROVED);
        assertThat(review.getModeratedBy().getId()).isEqualTo("admin");
        assertThat(review.getModeratedAt()).isNotNull();

        assertThat(service.duyetDanhGia("review-1", false, "admin@example.com").getStatus()).isEqualTo(DanhGiaServiceImpl.STATUS_HIDDEN);
    }

    @Test
    @DisplayName("Duyệt đánh giá không tồn tại: 404")
    void duyetDanhGia_khongTonTai_404() {
        when(danhGiaRepository.findById("x")).thenReturn(Optional.empty());

        assertStatus(() -> service.duyetDanhGia("x", true, "admin@example.com"), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Trạng thái suy ra: hiển thị = APPROVED; chưa duyệt = PENDING; đã duyệt mà ẩn = HIDDEN")
    void statusOf() {
        assertThat(DanhGiaServiceImpl.statusOf(DanhGia.builder().isVisible(true).build())).isEqualTo("APPROVED");
        assertThat(DanhGiaServiceImpl.statusOf(DanhGia.builder().isVisible(false).build())).isEqualTo("PENDING_MODERATION");
        assertThat(DanhGiaServiceImpl.statusOf(DanhGia.builder().isVisible(false).moderatedAt(LocalDateTime.now()).build())).isEqualTo("HIDDEN");
    }

    @Test
    @DisplayName("Danh sách admin: trạng thái lạ 400; chữ thường được chuẩn hóa")
    void danhSachAdmin_locTrangThai() {
        assertStatus(() -> service.getDanhSachAdmin("abc", 0, 10), HttpStatus.BAD_REQUEST);

        when(danhGiaRepository.findTourReviewsForAdmin("APPROVED", PageRequest.of(0, 10))).thenReturn(new PageImpl<>(List.of()));
        assertThat(service.getDanhSachAdmin(" approved ", 0, 10).getTotal()).isZero();
    }

    @Test
    @DisplayName("Danh sách public: không lộ email người đánh giá và mã booking")
    void danhGiaPublic_khongLoThongTin() {
        DanhGia review = DanhGia.builder().nguoiDung(customer).targetType(ReviewTargetType.TOUR).targetId("booking-1").rating(5).isVisible(true).build();
        when(danhGiaRepository.findPublicTourReviews(eq("tour-1"), any())).thenReturn(new PageImpl<>(List.of(review)));
        when(datTourRepository.findAllById(any())).thenReturn(List.of(booking));

        DanhGiaResponse item = service.getDanhGiaTour("tour-1", 0, 10).getData().get(0);

        assertThat(item.getReviewerEmail()).isNull();
        assertThat(item.getBookingCode()).isNull();
        assertThat(item.getTourName()).isEqualTo("Đà Nẵng");
    }

    private DanhGiaRequest request(int rating, String comment) {
        DanhGiaRequest request = new DanhGiaRequest();
        request.setDatTourId("booking-1");
        request.setRating(rating);
        request.setComment(comment);
        return request;
    }

    private NguoiDung user(String id, String email) {
        NguoiDung user = new NguoiDung();
        user.setId(id);
        user.setEmail(email);
        user.setFullName("Người " + id);
        return user;
    }

    private void assertStatus(ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOf(CommonException.class).hasFieldOrPropertyWithValue("httpStatus", status);
    }
}
