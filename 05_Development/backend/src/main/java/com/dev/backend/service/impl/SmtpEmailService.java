package com.dev.backend.service.impl;

import com.dev.backend.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;

/**
 * Cài đặt EmailService gửi email thật qua SMTP (app.mail.mode=smtp), cấu hình ở spring.mail.*.
 * Gửi đồng bộ; lỗi được ném ra để nơi gọi ghi nhận (vd emailDelivered=false) — nội dung email không ghi ra log.
 */
@Service
@Slf4j
@ConditionalOnExpression("'${app.mail.mode:log}'.equalsIgnoreCase('smtp')")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final String fromName;

    public SmtpEmailService(JavaMailSender mailSender,
                            @Value("${app.mail.from:}") String from,
                            @Value("${app.mail.from-name:PhucNguyen Resort}") String fromName,
                            @Value("${spring.mail.username:}") String username,
                            @Value("${spring.mail.password:}") String password) {
        if (StringUtils.isAnyBlank(username, password)) {
            throw new IllegalStateException("app.mail.mode=smtp nhưng chưa cấu hình MAIL_USERNAME / MAIL_PASSWORD");
        }
        this.mailSender = mailSender;
        this.from = StringUtils.defaultIfBlank(from, username);
        this.fromName = fromName;
    }

    @Override
    public void send(String to, String subject, String body) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(from, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(message);
            log.info("[EMAIL][mode=smtp] Đã gửi '{}' tới {}", subject, maskEmail(to));
        } catch (MessagingException | UnsupportedEncodingException | MailException ex) {
            log.error("[EMAIL][mode=smtp] Gửi '{}' tới {} thất bại: {}", subject, maskEmail(to), ex.getMessage());
            throw new IllegalStateException("Gửi email thất bại", ex);
        }
    }

    private static String maskEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        return at <= 1 ? "***" : email.charAt(0) + "***" + email.substring(at);
    }

    @Override
    public boolean isDevMode() {
        return false;
    }
}
