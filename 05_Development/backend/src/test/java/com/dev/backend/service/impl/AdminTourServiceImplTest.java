package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Tour;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.TourRepository;
import org.assertj.core.api.ThrowableAssert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC04: quản trị tour và lịch khởi hành (BR-BIZ-08/09, BR-LEGAL-16/19, BR17-5). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AdminTourServiceImplTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String TOUR_ID = "tour-1";
    private static final String LICH_ID = "lich-1";

    @Mock
    private TourRepository tourRepository;
    @Mock
    private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Mock
    private DatTourRepository datTourRepository;
    @Mock
    private NguoiDungRepository nguoiDungRepository;
    @Spy
    private TourMapper tourMapper = new TourMapper();

    @InjectMocks
    private AdminTourServiceImpl service;

    private Tour tour;
    private LichKhoiHanhTour lich;
    private final LocalDate futureDate = LocalDate.now(VN_ZONE).plusDays(10);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tourMapper, "datTourRepository", datTourRepository);
        tour = Tour.builder().code("DANANG").name("Đà Nẵng").pricePerPerson(new BigDecimal("550000")).build();
        tour.setId(TOUR_ID);
        lich = LichKhoiHanhTour.builder().tour(tour).departureDate(futureDate).departureTime(LocalTime.of(8, 0))
                .capacity(10).bookedSeats(4).status(DepartureStatus.SCHEDULED).build();
        lich.setId(LICH_ID);
        when(tourRepository.findById(TOUR_ID)).thenReturn(Optional.of(tour));
        when(lichKhoiHanhRepository.findById(LICH_ID)).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findByIdForUpdate(LICH_ID)).thenReturn(Optional.of(lich));
        when(lichKhoiHanhRepository.findAllByTourForAdmin(TOUR_ID)).thenReturn(List.of());
    }

    /* ==================================== Tour ==================================== */

    @Test
    @DisplayName("Tạo tour: mã viết hoa, cắt khoảng trắng, ảnh loại trùng và giữ thứ tự")
    void taoTour_chuanHoaDuLieu() {
        when(tourRepository.existsByCodeIgnoreCase("HOIAN-01")).thenReturn(false);

        TourResponse response = service.taoTour(tourRequest(" hoian-01 ", List.of("a.jpg", " b.jpg ", "a.jpg", "  ")));

        assertThat(response.getCode()).isEqualTo("HOIAN-01");
        assertThat(response.getName()).isEqualTo("Tour mới");
        assertThat(response.getImages()).containsExactly("a.jpg", "b.jpg");
        assertThat(response.getIsActive()).isTrue();
        verify(tourRepository).save(any(Tour.class));
    }

    @Test
    @DisplayName("Mã tour đã tồn tại: 409")
    void taoTour_trungMa_409() {
        when(tourRepository.existsByCodeIgnoreCase("DANANG")).thenReturn(true);

        assertStatus(() -> service.taoTour(tourRequest("danang", List.of("a.jpg"))), HttpStatus.CONFLICT);
        verify(tourRepository, never()).save(any());
    }

    @Test
    @DisplayName("BR-BIZ-08: mở bán mà không có ảnh: 400; để nháp (ngừng bán) thì được")
    void taoTour_khongAnh() {
        assertStatus(() -> service.taoTour(tourRequest("NEW", List.of())), HttpStatus.BAD_REQUEST);

        TourRequest draft = tourRequest("NEW", List.of());
        draft.setIsActive(false);
        assertThat(service.taoTour(draft).getIsActive()).isFalse();
    }

    @Test
    @DisplayName("Tọa độ phải nhập đủ cả vĩ độ và kinh độ")
    void taoTour_thieuToaDo_400() {
        TourRequest request = tourRequest("NEW", List.of("a.jpg"));
        request.setLatitude(new BigDecimal("16.05"));

        assertThatThrownBy(() -> service.taoTour(request))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("vĩ độ và kinh độ");
    }

    @Test
    @DisplayName("Sửa tour: đổi sang mã của tour khác: 409")
    void capNhatTour_trungMaTourKhac_409() {
        when(tourRepository.existsByCodeIgnoreCaseAndIdNot("KHAC", TOUR_ID)).thenReturn(true);

        assertStatus(() -> service.capNhatTour(TOUR_ID, tourRequest("khac", List.of("a.jpg"))), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("BR-LEGAL-16: bật bán tour thiếu Cảnh báo an toàn / Bảo hiểm / ảnh: 400; tắt bán thì luôn được")
    void capNhatTrangThaiBan() {
        tour.setIsActive(false);
        assertStatus(() -> service.capNhatTrangThaiBan(TOUR_ID, true), HttpStatus.BAD_REQUEST);
        assertThat(tour.getIsActive()).isFalse();

        assertThat(service.capNhatTrangThaiBan(TOUR_ID, false).getIsActive()).isFalse();
    }

    @Test
    @DisplayName("BR-BIZ-09: tour đang có booking PENDING/CONFIRMED không xóa được")
    void xoaTour_dangCoBooking_409() {
        when(datTourRepository.existsByLichKhoiHanh_Tour_IdAndStatusIn(eq(TOUR_ID), any())).thenReturn(true);

        assertStatus(() -> service.xoaTour(TOUR_ID), HttpStatus.CONFLICT);
        verify(tourRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Tour đã có lịch sử booking: không xóa được, phải chuyển Ngừng bán")
    void xoaTour_coLichSu_409() {
        when(datTourRepository.existsByLichKhoiHanh_Tour_Id(TOUR_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.xoaTour(TOUR_ID))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("Ngừng bán");
    }

    @Test
    @DisplayName("Tour chưa có booking: xóa kèm lịch khởi hành")
    void xoaTour_chuaCoBooking_xoa() {
        when(lichKhoiHanhRepository.findAllByTourForAdmin(TOUR_ID)).thenReturn(List.of(lich));

        service.xoaTour(TOUR_ID);

        verify(lichKhoiHanhRepository).deleteAll(List.of(lich));
        verify(tourRepository).delete(tour);
    }

    @Test
    @DisplayName("Tour không tồn tại: 404")
    void tourKhongTonTai_404() {
        when(tourRepository.findById("x")).thenReturn(Optional.empty());

        assertStatus(() -> service.getChiTietTour("x"), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Phân trang danh sách tour: page âm về 0, size bị chặn tối đa 100, từ khóa rỗng thành null")
    void danhSachTour_chuanHoaPhanTrang() {
        Page<Tour> empty = new PageImpl<>(List.of());
        when(tourRepository.adminSearch(isNull(), isNull(), eq(PageRequest.of(0, 100)))).thenReturn(empty);

        assertThat(service.getDanhSachTour("  ", null, -3, 5000).getSize()).isEqualTo(100);
    }

    /* ================================ Lịch khởi hành ================================ */

    @Test
    @DisplayName("Tạo lịch hợp lệ: SCHEDULED, 0 chỗ đã đặt, gắn HDV")
    void taoLich_hopLe() {
        when(nguoiDungRepository.findById("guide-1")).thenReturn(Optional.of(guide("TOUR_GUIDE", UserStatus.ACTIVE)));

        LichKhoiHanhResponse response = service.taoLichKhoiHanh(TOUR_ID, lichRequest(futureDate, LocalTime.of(9, 0), 20, "guide-1", null));

        assertThat(response.getStatus()).isEqualTo(DepartureStatus.SCHEDULED);
        assertThat(response.getBookedSeats()).isZero();
        assertThat(response.getAvailableSlots()).isEqualTo(20);
        assertThat(response.getGuideId()).isEqualTo("guide-1");
    }

    @Test
    @DisplayName("UC04: ngày khởi hành trong quá khứ: 400")
    void taoLich_ngayQuaKhu_400() {
        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, lichRequest(LocalDate.now(VN_ZONE).minusDays(1), null, 20, null, null)), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("UC04: giờ khởi hành đã qua trong cùng ngày: 400; chưa nhập giờ thì chỉ xét ngày")
    void taoLich_gioDaQua() {
        LocalDateTime past = LocalDateTime.now(VN_ZONE).minusMinutes(1);
        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, lichRequest(past.toLocalDate(), past.toLocalTime(), 20, null, null)), HttpStatus.BAD_REQUEST);

        assertThat(service.taoLichKhoiHanh(TOUR_ID, lichRequest(LocalDate.now(VN_ZONE), null, 20, null, null)).getStatus())
                .isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("Trùng ngày giờ với lịch khác của tour: 409")
    void taoLich_trungNgayGio_409() {
        when(lichKhoiHanhRepository.existsByTour_IdAndDepartureDateAndDepartureTime(TOUR_ID, futureDate, LocalTime.of(9, 0))).thenReturn(true);

        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, lichRequest(futureDate, LocalTime.of(9, 0), 20, null, null)), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("HDV không tồn tại 404; không phải vai trò HDV hoặc không còn hoạt động 400")
    void taoLich_hdvKhongHopLe() {
        LichKhoiHanhRequest request = lichRequest(futureDate, LocalTime.of(9, 0), 20, "guide-1", null);

        when(nguoiDungRepository.findById("guide-1")).thenReturn(Optional.empty());
        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, request), HttpStatus.NOT_FOUND);

        when(nguoiDungRepository.findById("guide-1")).thenReturn(Optional.of(guide("RECEPTIONIST", UserStatus.ACTIVE)));
        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, request), HttpStatus.BAD_REQUEST);

        when(nguoiDungRepository.findById("guide-1")).thenReturn(Optional.of(guide("TOUR_GUIDE", UserStatus.LOCKED)));
        assertStatus(() -> service.taoLichKhoiHanh(TOUR_ID, request), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR-LEGAL-19: sức chứa nhỏ hơn số chỗ đã đặt: 400")
    void capNhatLich_sucChuaNhoHonDaDat_400() {
        assertThatThrownBy(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 3, null, null)))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("(4)");
    }

    @Test
    @DisplayName("Sức chứa bằng đúng số chỗ đã đặt: tự chuyển FULL; tăng sức chứa: mở bán lại")
    void capNhatLich_tuTinhFull() {
        assertThat(service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 4, null, null)).getStatus())
                .isEqualTo(DepartureStatus.FULL);

        assertThat(service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 8, null, DepartureStatus.FULL)).getStatus())
                .isEqualTo(DepartureStatus.SCHEDULED);
    }

    @Test
    @DisplayName("Lịch đã có khách đặt: không đổi được ngày giờ")
    void capNhatLich_coKhach_khongDoiNgayGio_409() {
        when(datTourRepository.existsByLichKhoiHanh_IdAndStatusIn(eq(LICH_ID), any())).thenReturn(true);

        assertStatus(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate.plusDays(1), LocalTime.of(8, 0), 10, null, null)), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Lịch còn booking hiệu lực: không hủy được")
    void capNhatLich_huyKhiConBooking_409() {
        when(datTourRepository.existsByLichKhoiHanh_IdAndStatusIn(eq(LICH_ID), any())).thenReturn(true);

        assertStatus(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 10, null, DepartureStatus.CANCELLED)), HttpStatus.CONFLICT);
    }

    @ParameterizedTest
    @EnumSource(value = DepartureStatus.class, names = {"DEPARTED", "COMPLETED"})
    @DisplayName("BR17-5: admin không tự chuyển sang Đã khởi hành / Đã hoàn thành")
    void capNhatLich_adminKhongTuKhoiHanh_400(DepartureStatus status) {
        assertStatus(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 10, null, status)), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Chuyến đã khởi hành thực tế: không đổi trạng thái, không đổi ngày giờ")
    void capNhatLich_daKhoiHanh_409() {
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(LocalDateTime.now(VN_ZONE));

        assertStatus(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 10, null, DepartureStatus.CANCELLED)), HttpStatus.CONFLICT);
        assertStatus(() -> service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate.plusDays(1), LocalTime.of(8, 0), 10, null, null)), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("BR17-13: chuyến DEPARTED cũ chưa có giờ thực tế, không còn booking: admin vẫn hủy được")
    void capNhatLich_departedCu_vanHuyDuoc() {
        lich.setStatus(DepartureStatus.DEPARTED);
        lich.setActualDepartureAt(null);

        assertThat(service.capNhatLichKhoiHanh(LICH_ID, lichRequest(futureDate, LocalTime.of(8, 0), 10, null, DepartureStatus.CANCELLED)).getStatus())
                .isEqualTo(DepartureStatus.CANCELLED);
    }

    @Test
    @DisplayName("Lịch đã có booking (kể cả đã kết thúc): không xóa được; chưa có thì xóa")
    void xoaLich() {
        when(datTourRepository.existsByLichKhoiHanh_Id(LICH_ID)).thenReturn(true);
        assertStatus(() -> service.xoaLichKhoiHanh(LICH_ID), HttpStatus.CONFLICT);
        verify(lichKhoiHanhRepository, never()).delete(any());

        when(datTourRepository.existsByLichKhoiHanh_Id(LICH_ID)).thenReturn(false);
        service.xoaLichKhoiHanh(LICH_ID);
        verify(lichKhoiHanhRepository).delete(lich);
    }

    @Test
    @DisplayName("Danh sách HDV: chỉ lấy tài khoản TOUR_GUIDE đang hoạt động")
    void danhSachHuongDanVien() {
        NguoiDung guide = guide("TOUR_GUIDE", UserStatus.ACTIVE);
        guide.setFullName("Võ Minh Khôi");
        when(nguoiDungRepository.findByRoleCodeAndStatus("TOUR_GUIDE", UserStatus.ACTIVE)).thenReturn(List.of(guide));

        assertThat(service.getDanhSachHuongDanVien()).singleElement()
                .hasFieldOrPropertyWithValue("id", "guide-1")
                .hasFieldOrPropertyWithValue("fullName", "Võ Minh Khôi");
    }

    @Test
    @DisplayName("Booking không tồn tại: 404")
    void chiTietBooking_khongTonTai_404() {
        when(datTourRepository.findById(anyString())).thenReturn(Optional.empty());

        assertStatus(() -> service.getChiTietBooking("x"), HttpStatus.NOT_FOUND);
    }

    /* ================================== Helpers ================================== */

    private TourRequest tourRequest(String code, List<String> images) {
        TourRequest request = new TourRequest();
        request.setCode(code);
        request.setName(" Tour mới ");
        request.setDurationHours(new BigDecimal("6"));
        request.setPricePerPerson(new BigDecimal("500000"));
        request.setMinParticipants(1);
        request.setSafetyWarning("Giữ an toàn");
        request.setInsuranceInfo("Có bảo hiểm");
        request.setImages(images);
        return request;
    }

    private LichKhoiHanhRequest lichRequest(LocalDate date, LocalTime time, int capacity, String guideId, DepartureStatus status) {
        LichKhoiHanhRequest request = new LichKhoiHanhRequest();
        request.setDepartureDate(date);
        request.setDepartureTime(time);
        request.setCapacity(capacity);
        request.setGuideId(guideId);
        request.setStatus(status);
        return request;
    }

    private NguoiDung guide(String roleCode, UserStatus status) {
        VaiTro role = new VaiTro();
        role.setCode(roleCode);
        NguoiDung guide = new NguoiDung();
        guide.setId("guide-1");
        guide.setStatus(status);
        guide.setRoles(Set.of(role));
        return guide;
    }

    private void assertStatus(ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOf(CommonException.class).hasFieldOrPropertyWithValue("httpStatus", status);
    }
}
