package com.dev.backend.service;

/**
 * Email Service API (tác nhân phụ trong UC01/UC03/UC05).
 * Hiện tại cài đặt LoggingEmailService (app.mail.mode=log): chỉ ghi nội dung email ra log ứng dụng
 * để demo/kiểm thử. Khi có SMTP/SendGrid, thêm 1 implementation mới và đổi app.mail.mode.
 *
 * KHÔNG ném exception ra ngoài làm hỏng nghiệp vụ: implementation tự retry/log (EF01-C).
 */
public interface EmailService {

    void send(String to, String subject, String body);

    /** true khi đang ở chế độ log (dev/demo) — cho phép trả thêm thông tin dev-only (link xác thực, mật khẩu tạm) trong response. */
    boolean isDevMode();
}
