package com.dev.backend.scheduler;

import com.dev.backend.service.privacy.PersonalDataPurgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Tự động xóa dữ liệu cá nhân theo đơn
 * (04_Implement/08_Data_Erasure_Request_Design.md), chạy theo
 * app.privacy.purge-job-cron (mặc định phút 15 mỗi giờ):
 * 1. Đưa đơn vừa kết thúc vào hàng chờ.
 * 2. Xóa các mục tới hạn — mỗi đơn một transaction riêng, một đơn lỗi không
 * chặn đơn khác; lỗi được ghi
 * attempts / last_error và thử lại ở lượt sau.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class PersonalDataPurgeScheduler {

    /** Giới hạn mỗi lượt để job không chạy quá lâu; còn lại để lượt sau. */
    static final int BATCH_SIZE = 200;

    private final PersonalDataPurgeService purgeService;

    @Scheduled(cron = "${app.privacy.purge-job-cron:0 15 * * * *}")
    public void run() {
        try {
            int enqueued = purgeService.enqueueEndedBookings();
            if (enqueued > 0)
                log.info("Hàng chờ xóa dữ liệu: thêm {} đơn đã kết thúc", enqueued);
        } catch (RuntimeException exception) {
            log.error("Job xóa dữ liệu cá nhân: lỗi khi đưa đơn vào hàng chờ", exception);
        }
        purgeDueEntries();
    }

    /** @return số đơn đã xóa dữ liệu */
    public int purgeDueEntries() {
        List<String> dueIds = purgeService.findDueIds(BATCH_SIZE);
        int purged = 0;
        for (String id : dueIds) {
            try {
                if (purgeService.purgeDue(id))
                    purged++;
            } catch (RuntimeException exception) {
                log.error("Không xóa được dữ liệu cá nhân của mục hàng chờ {}", id, exception);
                try {
                    int attempts = purgeService.recordFailure(id,
                            exception.getClass().getSimpleName() + ": " + exception.getMessage());
                    if (attempts == PersonalDataPurgeService.ALERT_ATTEMPTS)
                        log.error("Mục hàng chờ {} đã lỗi {} lần liên tiếp — cần admin xem last_error", id, attempts);
                } catch (RuntimeException recordException) {
                    log.error("Không ghi được lỗi cho mục hàng chờ {}", id, recordException);
                }
            }
        }
        if (purged > 0)
            log.info("Đã xóa dữ liệu cá nhân của {} đơn tới hạn", purged);
        return purged;
    }
}
