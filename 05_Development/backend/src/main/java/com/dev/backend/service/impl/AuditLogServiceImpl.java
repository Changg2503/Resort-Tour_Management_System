package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.repository.NhatKyKiemToanRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.util.RequestUtils;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * BR-LEGAL-05 — ghi nhật ký kiểm toán.
 *
 * Thiết kế (sửa theo review Phase 0: M1, M5, BUG-P0-03):
 * - Thông tin actor/IP/User-Agent được chụp NGAY tại thời điểm gọi (vì sau đó có thể đổi thread).
 * - Nếu đang ở trong transaction nghiệp vụ: KHÔNG mở transaction lồng (tránh 1 request giữ 2 kết nối DB ->
 *   cạn pool). Bản ghi được đưa vào hàng đợi và ghi bởi 1 thread riêng SAU KHI transaction nghiệp vụ kết thúc
 *   (commit hoặc rollback — rollback vẫn ghi, kèm hậu tố "[rollback]" để lưu vết hành động thất bại).
 * - Nếu không có transaction: ghi đồng bộ trong transaction riêng.
 * - Mọi lỗi khi ghi audit (kể cả lỗi lúc flush/commit) đều bị chặn lại + log.error — không làm hỏng nghiệp vụ.
 * - Cắt độ dài mọi trường cho khớp cột để lỗi "Data too long" không xảy ra.
 */
@Service
@Slf4j
public class AuditLogServiceImpl implements AuditLogService {

    private final NhatKyKiemToanRepository repository;
    private final TransactionTemplate txTemplate;   // null trong unit test thuần Mockito
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "audit-log-writer");
        t.setDaemon(true);
        return t;
    });

    public AuditLogServiceImpl(NhatKyKiemToanRepository repository,
                               ObjectProvider<PlatformTransactionManager> txManager) {
        this.repository = repository;
        PlatformTransactionManager tm = txManager == null ? null : txManager.getIfAvailable();
        if (tm != null) {
            this.txTemplate = new TransactionTemplate(tm);
            this.txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        } else {
            this.txTemplate = null;
        }
    }

    @Override
    public void log(AuditAction action, String targetType, String targetId, String detail) {
        logAs(SecurityUtils.currentUserId().orElse(null),
                SecurityUtils.currentRole().orElse(null),
                action, targetType, targetId, detail);
    }

    @Override
    public void logAs(String actorId, String actorRole, AuditAction action,
                      String targetType, String targetId, String detail) {
        final NhatKyKiemToan entry;
        try {
            entry = NhatKyKiemToan.builder()
                    .actorId(cut(actorId, 36))
                    .actorRole(cut(actorRole, 30))
                    .action(action)
                    .targetType(cut(targetType, 50))
                    .targetId(cut(targetId, 36))
                    .detail(cut(detail, 1000))
                    .ipAddress(cut(RequestUtils.currentClientIp(), 45))
                    .userAgent(cut(RequestUtils.currentUserAgent(), 255))
                    .build();
        } catch (RuntimeException ex) {
            log.error("Không dựng được audit log action={}: {}", action, ex.getMessage());
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        entry.setDetail(cut((entry.getDetail() == null ? "" : entry.getDetail() + " ") + "[rollback]", 1000));
                    }
                    try {
                        writer.execute(() -> persist(entry));
                    } catch (RuntimeException ex) {   // executor đã shutdown
                        persist(entry);
                    }
                }
            });
        } else {
            persist(entry);
        }
    }

    private void persist(NhatKyKiemToan entry) {
        try {
            if (txTemplate != null) {
                txTemplate.executeWithoutResult(s -> repository.saveAndFlush(entry));
            } else {
                repository.saveAndFlush(entry);
            }
        } catch (RuntimeException ex) {
            // Không để lỗi audit làm hỏng nghiệp vụ; vẫn để lại dấu vết trong log ứng dụng (không chứa PII)
            log.error("Không ghi được audit log action={} target={}:{} — {}",
                    entry.getAction(), entry.getTargetType(), entry.getTargetId(), ex.getMessage());
        }
    }

    /** Chờ ghi nốt hàng đợi khi tắt ứng dụng. */
    @PreDestroy
    void shutdown() throws InterruptedException {
        writer.shutdown();
        if (!writer.awaitTermination(10, TimeUnit.SECONDS)) {
            log.warn("Hết thời gian chờ ghi audit log khi tắt ứng dụng");
        }
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
