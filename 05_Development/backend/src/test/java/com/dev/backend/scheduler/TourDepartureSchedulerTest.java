package com.dev.backend.scheduler;

import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.service.TourService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC17 — job tự đóng danh sách điểm danh (BR17-12) — Module 4
 * [LAYER] Scheduler | [ADR] ADR-001
 */
@ExtendWith(MockitoExtension.class)
class TourDepartureSchedulerTest {

    @Mock private LichKhoiHanhTourRepository lichKhoiHanhTourRepository;
    @Mock private TourService tourService;

    @InjectMocks private TourDepartureScheduler scheduler;

    @Test
    void tuDongDongDiemDanh_khiTat_khongQuetChuyenNao() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", false);

        scheduler.autoCloseAttendance();

        verifyNoInteractions(tourService);
    }

    @Test
    void tuDongDongDiemDanh_loiOMotChuyen_vanXuLyChuyenKeTiep() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", true);
        when(tourService.timLichQuaHanDiemDanh()).thenReturn(List.of("lich-1", "lich-2"));
        when(tourService.tuDongDongDiemDanh("lich-1")).thenThrow(new IllegalStateException("lỗi DB"));
        when(tourService.tuDongDongDiemDanh("lich-2")).thenReturn(true);

        scheduler.autoCloseAttendance();

        verify(tourService).tuDongDongDiemDanh("lich-2");
    }

    @Test
    void tuDongDongDiemDanh_loiKhiTimChuyen_khongNemRaNgoai() {
        ReflectionTestUtils.setField(scheduler, "autoCloseAttendanceEnabled", true);
        when(tourService.timLichQuaHanDiemDanh()).thenThrow(new IllegalStateException("mất kết nối"));

        scheduler.autoCloseAttendance();

        verify(tourService, never()).tuDongDongDiemDanh(any());
    }

    @Test
    void tuDongChuyenDeparted_macDinhTat_khongCapNhatDb() {
        ReflectionTestUtils.setField(scheduler, "autoDepartEnabled", false);

        scheduler.autoMarkDeparted();

        verifyNoInteractions(lichKhoiHanhTourRepository);
    }

    @Test
    void tuDongChuyenDeparted_khiBat_goiCapNhatTheoGioVietNam() {
        ReflectionTestUtils.setField(scheduler, "autoDepartEnabled", true);

        scheduler.autoMarkDeparted();

        verify(lichKhoiHanhTourRepository).markDepartedBeforeNow(any(), any());
    }
}
