package com.dev.backend.scheduler;

import com.dev.backend.repository.LichKhoiHanhTourRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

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
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class TourDepartureScheduler {

    static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final LichKhoiHanhTourRepository lichKhoiHanhTourRepository;

    /**
     * Chạy đầu mỗi giờ (cron 6 field: giây phút giờ ngày tháng thứ).
     * Configurable qua {@code app.tour-scheduler.departure-cron}.
     */
    @Scheduled(cron = "${app.tour-scheduler.departure-cron:0 0 * * * *}")
    @Transactional
    public void autoMarkDeparted() {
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
}
