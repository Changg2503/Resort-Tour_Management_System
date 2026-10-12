package com.dev.backend.service;

/**
 * Email Service API (tác nhân phụ trong UC01/UC03/UC05).
 * Cài đặt theo app.mail.mode:
 *   - log  : LoggingEmailService — chỉ ghi nội dung email ra log (demo/kiểm thử).
 *   - smtp : SmtpEmailService    — gửi thật qua SMTP (spring.mail.*).
 *
 * send() ném RuntimeException khi gửi thất bại; nơi gọi tự bắt để lỗi email không làm hỏng nghiệp vụ (EF01-C).
 */
public interface EmailService {

    void send(String to, String subject, String body);

    /** true khi đang ở chế độ log (dev/demo) — cho phép trả thêm thông tin dev-only (link xác thực, mật khẩu tạm) trong response. */
    boolean isDevMode();
}
