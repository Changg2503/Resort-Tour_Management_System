package com.dev.backend.scheduler;

import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.service.TourService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** UC17 (BR17-12): job tự đóng danh sách điểm danh và job chuyển trạng thái cũ (mặc định tắt). */
@ExtendWith(MockitoExtension.class)
class TourDepartureSchedulerTest {

    @Mock
    private LichKhoiHanhTourRepository lichKhoiHanhTourRepository;
    @Mock
    private TourService tourService;

    @InjectMocks
    private TourDepartureScheduler scheduler;

    @Test
    @DisplayName("Job chuyển DEPARTED tự động mặc định tắt: không cập nhật gì")
    void autoDepart_macDinhTat() {
        scheduler.autoMarkDeparted();

        verifyNoInteractions(lichKhoiHanhTourRepository);
    }

    @Test
    @DisplayName("Bật lại job cũ: chuyển các lịch đã qua giờ khởi hành")
    void autoDepart_khiBat() {
        ReflectionTestUtils.setField(scheduler, "autoDepartEnabled", true);
        when(lichKhoiHanhTourRepository.markDepartedBeforeNow(any(), any())).thenReturn(2);

        scheduler.autoMarkDeparted();

        verify(lichKhoiHanhTourRepository).markDepartedBeforeNow(any(), any());
        assertThat(scheduler.markDeparted()).isEqualTo(2);
    }

    @Test
    @DisplayName("Lỗi DB ở job cũ không làm chết scheduler")
    void autoDepart_loi_khongNemRaNgoai() {
        ReflectionTestUtils.setField(scheduler, "autoDepartEnabled", true);
        when(lichKhoiHanhTourRepository.markDepartedBeforeNow(any(), any())).thenThrow(new RuntimeException("db"));

        scheduler.autoMarkDeparted();
    }

    @Test
    @DisplayName("Tắt tự đóng điểm danh: không quét")
    void autoClose_tat() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", false);

        scheduler.autoCloseAttendance();

        verifyNoInteractions(tourService);
    }

    @Test
    @DisplayName("Một chuyến lỗi không ảnh hưởng chuyến khác")
    void autoClose_motChuyenLoi_vanXuLyChuyenKhac() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", true);
        when(tourService.timLichQuaHanDiemDanh()).thenReturn(List.of("loi", "ok"));
        when(tourService.tuDongDongDiemDanh("loi")).thenThrow(new RuntimeException("deadlock"));
        when(tourService.tuDongDongDiemDanh("ok")).thenReturn(true);

        scheduler.autoCloseAttendance();

        verify(tourService).tuDongDongDiemDanh("ok");
    }

    @Test
    @DisplayName("Lỗi khi tìm chuyến quá hạn: dừng lượt này, không ném ra ngoài")
    void autoClose_loiKhiTim_khongNemRaNgoai() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", true);
        when(tourService.timLichQuaHanDiemDanh()).thenThrow(new RuntimeException("db"));

        scheduler.autoCloseAttendance();

        verify(tourService).timLichQuaHanDiemDanh();
    }
}
