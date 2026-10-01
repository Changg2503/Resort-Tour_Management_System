package com.dev.backend.scheduler;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.service.DataAnonymizationService;
import com.dev.backend.service.YeuCauDuLieuService;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Job lưu trữ dữ liệu (chạy theo app.data-retention.job-cron, mặc định 02:00 hằng ngày):
 * 1. BR-LEGAL-08: xóa ảnh giấy tờ 30 ngày sau check-out.
 * 1b. W2-M2: xóa khai báo lưu trú 30 ngày sau check-out nếu ĐÃ khai báo công an; chưa khai báo thì giữ (Luật Cư trú).
 * 2. EF05-B: cảnh báo yêu cầu xóa dữ liệu quá 72h chưa duyệt.
 * 3. BR-LEGAL-03: thử thực thi lại yêu cầu đã duyệt nhưng thực thi lỗi; quá hạn 72h -> log ERROR + audit.
 * Mỗi phần try/catch riêng để 1 phần lỗi không chặn phần khác. Các method public để test gọi trực tiếp.
 */
@Component
@Slf4j
public class DataRetentionScheduler {

    static final Set<BookingStatus> ACTIVE_BOOKING =
            Set.of(BookingStatus.PENDING, BookingStatus.CONFIRMED, BookingStatus.CHECKED_IN);

    private final HoSoKhachRepository hoSoKhachRepository;
    private final DataAnonymizationService dataAnonymizationService;
    private final YeuCauDuLieuService yeuCauDuLieuService;
    private final int idDocumentDays;

    /** Thay được trong test. */
    @Setter
    private Clock clock = Clock.systemDefaultZone();

    public DataRetentionScheduler(HoSoKhachRepository hoSoKhachRepository,
                                  DataAnonymizationService dataAnonymizationService,
                                  YeuCauDuLieuService yeuCauDuLieuService,
                                  @Value("${app.data-retention.id-document-days-after-checkout:30}") int idDocumentDays) {
        this.hoSoKhachRepository = hoSoKhachRepository;
        this.dataAnonymizationService = dataAnonymizationService;
        this.yeuCauDuLieuService = yeuCauDuLieuService;
        this.idDocumentDays = idDocumentDays;
    }

    @Scheduled(cron = "${app.data-retention.job-cron:0 0 2 * * *}")
    public void runDaily() {
        try {
            purgeExpiredIdDocuments();
        } catch (RuntimeException ex) {
            log.error("Job BR-LEGAL-08 (xóa ảnh giấy tờ) lỗi", ex);
        }
        try {
            purgeResidenceDeclarations();
        } catch (RuntimeException ex) {
            log.error("Job W2-M2 (xóa khai báo lưu trú) lỗi", ex);
        }
        try {
            escalateUnreviewedRequests();
        } catch (RuntimeException ex) {
            log.error("Job EF05-B (cảnh báo yêu cầu quá hạn) lỗi", ex);
        }
        try {
            retryApprovedRequests();
        } catch (RuntimeException ex) {
            log.error("Job BR-LEGAL-03 (thực thi lại yêu cầu xóa) lỗi", ex);
        }
    }

    /** BR-LEGAL-08. @return số ảnh đã xóa */
    public int purgeExpiredIdDocuments() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate cutoff = now.toLocalDate().minusDays(idDocumentDays);
        List<String> userIds = hoSoKhachRepository.findUserIdsWithExpiredIdDocument(
                cutoff, cutoff.atStartOfDay(), BookingStatus.CHECKED_OUT, ACTIVE_BOOKING);
        int purged = 0;
        for (String userId : userIds) {
            try {
                // kiểm tra lại điều kiện + khóa dòng bên trong (W2-m2)
                if (dataAnonymizationService.purgeIdDocument(userId, cutoff, idDocumentDays)) purged++;
            } catch (RuntimeException ex) {
                log.error("Không xóa được ảnh giấy tờ của người dùng {}", userId, ex);
            }
        }
        if (purged > 0) log.info("BR-LEGAL-08: đã xóa {} ảnh giấy tờ quá {} ngày sau check-out", purged, idDocumentDays);
        return purged;
    }

    /** W2-M2. @return số bản khai báo lưu trú đã xóa */
    public int purgeResidenceDeclarations() {
        LocalDate cutoff = LocalDate.now(clock).minusDays(idDocumentDays);
        return dataAnonymizationService.purgeResidenceDeclarations(cutoff, idDocumentDays);
    }

    /** EF05-B. @return số yêu cầu vừa cảnh báo */
    public int escalateUnreviewedRequests() {
        return yeuCauDuLieuService.escalateUnreviewed(LocalDateTime.now(clock));
    }

    /** BR-LEGAL-03. @return số yêu cầu thực thi thành công */
    public int retryApprovedRequests() {
        return yeuCauDuLieuService.retryProcessing(LocalDateTime.now(clock));
    }
}
