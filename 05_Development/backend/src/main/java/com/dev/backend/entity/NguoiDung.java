package com.dev.backend.entity;

import com.dev.backend.constant.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "nguoi_dung")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NguoiDung extends BaseEntity {
    @Column(nullable = false, length = 190, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private UserStatus status = UserStatus.PENDING_VERIFICATION;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "verification_token", length = 100)
    private String verificationToken;

    /** BR-BIZ-04: hạn của token xác thực email (24h). verificationToken lưu SHA-256 của token. */
    @Column(name = "verification_expires_at")
    private LocalDateTime verificationExpiresAt;

    /**
     * UC01 quên mật khẩu: BCrypt của mật khẩu tạm hệ thống gửi qua email. Mật khẩu cũ VẪN dùng được cho tới khi
     * người dùng đăng nhập bằng mật khẩu tạm (lúc đó mật khẩu tạm thay mật khẩu cũ + bắt đổi mật khẩu).
     */
    @Column(name = "temp_password_hash", length = 100)
    private String tempPasswordHash;

    /** Hạn của mật khẩu tạm (mặc định 30 phút). */
    @Column(name = "temp_password_expires_at")
    private LocalDateTime tempPasswordExpiresAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    /** BR-BIZ-02: số lần đăng nhập sai liên tiếp. */
    @Column(name = "failed_login_count", nullable = false)
    @Builder.Default
    private Integer failedLoginCount = 0;

    /** BR-BIZ-02: khóa tạm thời tới thời điểm này (5 lần sai -> 15 phút). */
    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    /** UC03: tài khoản nhân viên mới/được reset phải đổi mật khẩu tạm khi đăng nhập lần đầu. */
    @Column(name = "must_change_password", nullable = false)
    @Builder.Default
    private Boolean mustChangePassword = false;

    @Column(name = "anonymized_at")
    private LocalDateTime anonymizedAt;

    /** BR-DATA-04: soft delete. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /** nguoi_dung_vai_tro: cột assigned_at do DB tự điền DEFAULT. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "nguoi_dung_vai_tro",
            joinColumns = @JoinColumn(name = "nguoi_dung_id"),
            inverseJoinColumns = @JoinColumn(name = "vai_tro_id"))
    @Builder.Default
    private Set<VaiTro> roles = new HashSet<>();

    @OneToOne(mappedBy = "nguoiDung", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private HoSoKhach hoSoKhach;
}
