package com.dev.backend.entity;

import com.dev.backend.constant.enums.PurgeQueueStatus;
import com.dev.backend.constant.enums.PurgeTargetType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một đơn đã kết thúc đang chờ xóa dữ liệu cá nhân (04_Implement/08_Data_Erasure_Request_Design.md).
 * targetId trỏ tới dat_phong / dat_tour theo targetType — không có FK vì đa hình.
 */
@Entity
@Table(name = "hang_cho_xoa_du_lieu")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HangChoXoaDuLieu extends BaseEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private PurgeTargetType targetType;

    @Column(name = "target_id", nullable = false, length = 36)
    private String targetId;

    /** Trạng thái đơn lúc vào hàng chờ (CHECKED_OUT / COMPLETED / NO_SHOW / CANCELLED). */
    @Column(name = "trigger_status", nullable = false, length = 20)
    private String triggerStatus;

    @Column(name = "enqueued_at", nullable = false)
    private LocalDateTime enqueuedAt;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PurgeQueueStatus status = PurgeQueueStatus.SCHEDULED;

    @Column(name = "hold_reason", length = 255)
    private String holdReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "held_by")
    private NguoiDung heldBy;

    @Column(name = "held_at")
    private LocalDateTime heldAt;

    @Column(name = "purged_at")
    private LocalDateTime purgedAt;

    /** NULL = job tự động xóa. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purged_by")
    private NguoiDung purgedBy;

    /** Khách yêu cầu xóa ngay: lễ tân xác minh rồi đánh dấu để ADMIN xóa. Không đổi status — vẫn đếm ngược. */
    @Column(name = "purge_requested_at")
    private LocalDateTime purgeRequestedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purge_requested_by")
    private NguoiDung purgeRequestedBy;

    /** Cách đã xác minh khách (vd: đối chiếu CCCD với mã đơn). */
    @Column(name = "purge_request_note", length = 255)
    private String purgeRequestNote;

    @Column(nullable = false)
    @Builder.Default
    private Integer attempts = 0;

    @Column(name = "last_error", length = 255)
    private String lastError;
}
