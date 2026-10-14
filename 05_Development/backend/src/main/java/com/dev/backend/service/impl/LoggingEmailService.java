package com.dev.backend.service.impl;

import com.dev.backend.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

/** Cài đặt EmailService cho môi trường dev: in email ra log thay vì gửi thật. Dùng khi app.mail.mode khác "smtp". */
@Service
@ConditionalOnExpression("!'${app.mail.mode:log}'.equalsIgnoreCase('smtp')")
@Slf4j
public class LoggingEmailService implements EmailService {

    private final boolean devMode;

    public LoggingEmailService(@Value("${app.mail.mode:log}") String mode) {
        this.devMode = "log".equalsIgnoreCase(mode);
    }

    @Override
    public void send(String to, String subject, String body) {
        if (devMode) {
            log.info("[EMAIL][mode=log] to={} | subject={}\n{}", to, subject, body);
        } else {
            // BUG-P0-05: chưa có SMTP -> KHÔNG ghi nội dung (mật khẩu tạm, token) ra log ở môi trường thật
            log.warn("[EMAIL] Chưa cấu hình gửi email thật (app.mail.mode={}) — email '{}' tới {} KHÔNG được gửi. "
                    + "Đặt APP_MAIL_MODE=smtp để gửi thật.", "non-log", subject, maskEmail(to));
        }
    }

    private static String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }

    @Override
    public boolean isDevMode() {
        return devMode;
    }
}
