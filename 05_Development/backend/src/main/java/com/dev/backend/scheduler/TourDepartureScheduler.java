package com.dev.backend.scheduler;

import com.dev.backend.repository.LichKhoiHanhTourRepository;
import com.dev.backend.service.TourService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Job tự động đồng bộ trạng thái lịch khởi hành tour (chạy mỗi giờ, đầu giờ).
 *
 * <p>Quy tắc transition: SCHEDULED / FULL → DEPARTED khi thời điểm khởi hành
 * (departure_date + departure_time, NULL = 00:00:00) đã qua so với giờ hiện tại VN.
 *
 * <p>Không xử lý DEPARTED → COMPLETED: trạng thái đó được admin xác nhận thủ công
 * sau khi tour kết thúc thực tế.
 *
 * <p>Cron cấu hình qua {@code app.tour-scheduler.departure-cron}
 * (mặc định {@code 0 0 * * * *} = đầu mỗi giờ).
 *
 * <p><b>UC17 (cập nhật):</b> trạng thái "Đã khởi hành" nay do Hướng dẫn viên cập nhật khi đóng danh sách
 * điểm danh (kèm thời gian khởi hành thực tế). Job này vì vậy MẶC ĐỊNH TẮT; chỉ bật lại bằng
 * {@code app.tour-scheduler.auto-depart-enabled=true} nếu nhóm muốn quay về cơ chế tự động cũ.
 *
 * <p><b>UC17 (BR17-12, BR17-13):</b> job {@link #autoCloseAttendance()} chạy mỗi phút, tự đóng danh sách điểm danh
 * của các chuyến đã quá giờ khởi hành + 30 phút: đơn chưa điểm danh → Vắng mặt, chuyến → "Đã khởi hành".
 * Chuyến không có khách Có mặt được giữ nguyên để Quản trị viên hủy.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TourDepartureScheduler {

    static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final LichKhoiHanhTourRepository lichKhoiHanhTourRepository;
    private final TourService tourService;

    /** UC17 (BR17-12): mặc định bật — tự đóng danh sách điểm danh sau giờ khởi hành 30 phút. */
    @Value("${app.tour-scheduler.auto-close-attendance-enabled:true}")
    private boolean autoCloseAttendanceEnabled;

    /** UC17: mặc định tắt — HDV tự chuyển "Đã khởi hành" khi đóng danh sách điểm danh. */
    @Value("${app.tour-scheduler.auto-depart-enabled:false}")
    private boolean autoDepartEnabled;

    /**
     * Chạy đầu mỗi giờ (cron 6 field: giây phút giờ ngày tháng thứ).
     * Configurable qua {@code app.tour-scheduler.departure-cron}.
     */
    @Scheduled(cron = "${app.tour-scheduler.departure-cron:0 0 * * * *}")
    @Transactional
    public void autoMarkDeparted() {
        if (!autoDepartEnabled) {
            return;
        }
        try {
            int updated = markDeparted();
            if (updated > 0) {
                log.info("TourDepartureScheduler: đã chuyển {} lịch khởi hành sang DEPARTED", updated);
            }
        } catch (RuntimeException ex) {
            log.error("TourDepartureScheduler: lỗi khi auto-transition lịch khởi hành", ex);
        }
    }

    /**
     * Logic transition thực tế — tách riêng để dễ gọi trong test.
     *
     * @return số lịch khởi hành vừa được chuyển sang DEPARTED
     */
    @Transactional
    public int markDeparted() {
        ZonedDateTime now = ZonedDateTime.now(VN_ZONE);
        LocalDate nowDate = now.toLocalDate();
        LocalTime nowTime = now.toLocalTime();
        return lichKhoiHanhTourRepository.markDepartedBeforeNow(nowDate, nowTime);
    }

    /**
     * UC17 (BR17-12): mỗi phút quét các chuyến quá hạn điểm danh và tự đóng danh sách.
     * Mỗi chuyến xử lý trong transaction riêng để lỗi của 1 chuyến không ảnh hưởng chuyến khác.
     */
    @Scheduled(cron = "${app.tour-scheduler.attendance-close-cron:0 * * * * *}")
    public void autoCloseAttendance() {
        if (!autoCloseAttendanceEnabled) {
            return;
        }
        List<String> ids;
        try {
            ids = tourService.timLichQuaHanDiemDanh();
        } catch (RuntimeException ex) {
            log.error("TourDepartureScheduler: lỗi khi tìm chuyến quá hạn điểm danh", ex);
            return;
        }
        int dongTuDong = 0;
        for (String id : ids) {
            try {
                if (tourService.tuDongDongDiemDanh(id)) {
                    dongTuDong++;
                }
            } catch (RuntimeException ex) {
                log.error("TourDepartureScheduler: lỗi khi tự đóng danh sách điểm danh chuyến {}", id, ex);
            }
        }
        if (dongTuDong > 0) {
            log.info("TourDepartureScheduler: đã tự đóng danh sách điểm danh {} chuyến", dongTuDong);
        }
    }
}
