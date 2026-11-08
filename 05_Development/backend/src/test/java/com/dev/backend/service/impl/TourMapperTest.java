package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AttendanceOverdueReason;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.entity.LichKhoiHanhTour;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Quy tắc thời gian dùng chung cho service và job: BR-BIZ-32 (2 giờ), BR17-12/13 (hạn điểm danh). */
class TourMapperTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final TourMapper mapper = new TourMapper();

    @Test
    @DisplayName("BR-BIZ-32: chỉ nhận đặt khi khởi hành sau hiện tại + 2 giờ")
    void isBookable_moc2Gio() {
        LocalDateTime now = LocalDateTime.now(VN_ZONE);

        assertThat(mapper.isBookable(departure(now.plusHours(3)))).isTrue();
        assertThat(mapper.isBookable(departure(now.plusMinutes(119)))).isFalse();
        assertThat(mapper.isBookable(departure(now.minusDays(1)))).isFalse();
    }

    @Test
    @DisplayName("Lịch chưa nhập giờ: coi như 00:00 của ngày khởi hành")
    void isBookable_chuaNhapGio() {
        LichKhoiHanhTour today = LichKhoiHanhTour.builder().departureDate(LocalDate.now(VN_ZONE)).build();
        LichKhoiHanhTour nextWeek = LichKhoiHanhTour.builder().departureDate(LocalDate.now(VN_ZONE).plusDays(7)).build();

        assertThat(mapper.isBookable(today)).isFalse();
        assertThat(mapper.isBookable(nextWeek)).isTrue();
    }

    @Test
    @DisplayName("BR17-12: hạn điểm danh = giờ khởi hành + 30 phút; chưa nhập giờ thì 23:59:59; chưa có ngày thì null")
    void hanDiemDanh() {
        LocalDate date = LocalDate.of(2026, 11, 2);

        assertThat(TourMapper.attendanceDeadline(LichKhoiHanhTour.builder().departureDate(date).departureTime(LocalTime.of(8, 0)).build()))
                .isEqualTo(date.atTime(8, 30));
        assertThat(TourMapper.attendanceDeadline(LichKhoiHanhTour.builder().departureDate(date).build()))
                .isEqualTo(date.atTime(23, 59, 59));
        assertThat(TourMapper.attendanceDeadline(new LichKhoiHanhTour())).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = DepartureStatus.class, names = {"SCHEDULED", "FULL"})
    @DisplayName("Danh sách điểm danh mở với chuyến chưa khởi hành")
    void danhSachMo_chuaKhoiHanh(DepartureStatus status) {
        assertThat(TourMapper.isAttendanceOpen(LichKhoiHanhTour.builder().status(status).build())).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = DepartureStatus.class, names = {"COMPLETED", "CANCELLED"})
    @DisplayName("Danh sách điểm danh đóng với chuyến đã kết thúc / đã hủy")
    void danhSachDong_daKetThuc(DepartureStatus status) {
        assertThat(TourMapper.isAttendanceOpen(LichKhoiHanhTour.builder().status(status).build())).isFalse();
    }

    @Test
    @DisplayName("Dữ liệu cũ: DEPARTED chưa có giờ thực tế vẫn coi là chưa đóng; có giờ thực tế là đã đóng")
    void danhSach_departedCu() {
        assertThat(TourMapper.isAttendanceOpen(LichKhoiHanhTour.builder().status(DepartureStatus.DEPARTED).build())).isTrue();
        assertThat(TourMapper.isAttendanceOpen(LichKhoiHanhTour.builder().status(DepartureStatus.DEPARTED)
                .actualDepartureAt(LocalDateTime.now()).build())).isFalse();
    }

    @Test
    @DisplayName("Quá hạn điểm danh: đúng mốc hạn chưa tính là quá; danh sách đã đóng thì không tính")
    void quaHanDiemDanh() {
        LocalDate date = LocalDate.of(2026, 11, 2);
        LichKhoiHanhTour open = LichKhoiHanhTour.builder().departureDate(date).departureTime(LocalTime.of(8, 0)).status(DepartureStatus.SCHEDULED).build();
        LichKhoiHanhTour closed = LichKhoiHanhTour.builder().departureDate(date).departureTime(LocalTime.of(8, 0)).status(DepartureStatus.COMPLETED).build();

        assertThat(TourMapper.isAttendanceOverdue(open, date.atTime(8, 30))).isFalse();
        assertThat(TourMapper.isAttendanceOverdue(open, date.atTime(8, 30, 1))).isTrue();
        assertThat(TourMapper.isAttendanceOverdue(closed, date.atTime(9, 0))).isFalse();
    }

    @Test
    @DisplayName("BR17-13: phân loại lý do quá hạn để giao diện báo đúng tình huống")
    void lyDoQuaHan() {
        assertThat(TourMapper.overdueReason(Map.of(BookingStatus.COMPLETED, 1, BookingStatus.CONFIRMED, 2))).isEqualTo(AttendanceOverdueReason.AUTO_CLOSING);
        assertThat(TourMapper.overdueReason(Map.of())).isEqualTo(AttendanceOverdueReason.NO_BOOKING);
        assertThat(TourMapper.overdueReason(Map.of(BookingStatus.CONFIRMED, 2, BookingStatus.NO_SHOW, 1))).isEqualTo(AttendanceOverdueReason.NOT_CHECKED_IN);
        assertThat(TourMapper.overdueReason(Map.of(BookingStatus.NO_SHOW, 3))).isEqualTo(AttendanceOverdueReason.ALL_ABSENT);
    }

    private LichKhoiHanhTour departure(LocalDateTime dateTime) {
        return LichKhoiHanhTour.builder().departureDate(dateTime.toLocalDate()).departureTime(dateTime.toLocalTime()).build();
    }
}
