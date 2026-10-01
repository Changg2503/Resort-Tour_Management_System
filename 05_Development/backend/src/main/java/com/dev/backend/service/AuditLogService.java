package com.dev.backend.service;

import com.dev.backend.constant.enums.AuditAction;

/**
 * Ghi nhật ký kiểm toán (BR-LEGAL-05).
 * - detail: mô tả ngắn, KHÔNG chứa dữ liệu cá nhân (CCCD, email, SĐT, mật khẩu...). Chỉ ghi id / tên trường / giá trị enum.
 * - Ghi trong transaction riêng (REQUIRES_NEW) để vẫn còn log kể cả khi nghiệp vụ chính rollback / thất bại.
 * - Lỗi khi ghi log không được làm hỏng nghiệp vụ chính (chỉ log.error).
 */
public interface AuditLogService {

    /** Actor = người dùng đang đăng nhập (lấy từ SecurityContext), IP/User-Agent từ request hiện tại. */
    void log(AuditAction action, String targetType, String targetId, String detail);

    /** Dùng khi chưa có SecurityContext (đăng nhập, đăng ký, job định kỳ). actorId có thể null = hệ thống. */
    void logAs(String actorId, String actorRole, AuditAction action, String targetType, String targetId, String detail);
}
