package com.dev.backend.entity;

import com.dev.backend.constant.enums.AuditAction;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Nhật ký kiểm toán (BR-LEGAL-05) — append-only, lưu >= 5 năm.
 * Không có FK tới nguoi_dung; cột detail KHÔNG chứa dữ liệu cá nhân (CCCD, email, SĐT...).
 */
@Entity
@Table(name = "nhat_ky_kiem_toan")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NhatKyKiemToan extends BaseEntity {

    @Column(name = "actor_id", length = 36)
    private String actorId;

    @Column(name = "actor_role", length = 30)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AuditAction action;

    @Column(name = "target_type", length = 50)
    private String targetType;

    @Column(name = "target_id", length = 36)
    private String targetId;

    @Column(length = 1000)
    private String detail;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
