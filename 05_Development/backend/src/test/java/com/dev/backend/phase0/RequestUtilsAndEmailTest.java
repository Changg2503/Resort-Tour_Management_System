package com.dev.backend.phase0;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.dev.backend.service.impl.LoggingEmailService;
import com.dev.backend.util.RequestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/** Nền chung Phase 0 — RequestUtils (IP cho audit/consent/rate-limit) và LoggingEmailService (dev mode). */
class RequestUtilsAndEmailTest {

    @AfterEach
    void reset() {
        RequestUtils.setTrustForwardedHeaders(false);
        RequestContextHolder.resetRequestAttributes();
    }

    static MockHttpServletRequest req(String remote, String xff) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr(remote);
        if (xff != null) r.addHeader("X-Forwarded-For", xff);
        return r;
    }

    @Test
    @DisplayName("TC-UC01-08 | mặc định KHÔNG tin X-Forwarded-For (kẻ tấn công không né được rate limit bằng header giả)")
    void xffIgnoredByDefault() {
        assertThat(RequestUtils.clientIp(req("10.1.1.1", "8.8.8.8"))).isEqualTo("10.1.1.1");
        assertThat(RequestUtils.clientIp(null)).isNull();
        assertThat(RequestUtils.currentClientIp()).as("ngoài HTTP request").isNull();
        assertThat(RequestUtils.currentUserAgent()).isNull();
    }

    @Test
    @DisplayName("IP dài bất thường bị cắt còn 45 ký tự (vừa cột ip_address VARCHAR(45))")
    void ipTruncated() {
        RequestUtils.setTrustForwardedHeaders(true);
        assertThat(RequestUtils.clientIp(req("10.1.1.1", "x".repeat(100)))).hasSize(45);
    }

    @Test
    @DisplayName("LoggingEmailService: mode=log -> devMode=true; mode khác -> false; send không ném lỗi")
    void emailDevMode() {
        assertThat(new LoggingEmailService("log").isDevMode()).isTrue();
        assertThat(new LoggingEmailService("LOG").isDevMode()).isTrue();
        assertThat(new LoggingEmailService("smtp").isDevMode()).isFalse();
        assertThatCode(() -> new LoggingEmailService("smtp").send("a@b.c", "s", "b")).doesNotThrowAnyException();
    }

    @Nested
    @DisplayName("Regression BUG-P0 (đã sửa ở 0afd45e)")
    class RegressionFixedBugs {

        @Test
        @DisplayName("BUG-P0-04 | sau 1 reverse proxy tin cậy (nginx proxy_add_x_forwarded_for) IP thật là phần tử CUỐI; lấy phần tử đầu cho phép giả IP")
        void xffShouldUseRightmostTrustedHop() {
            RequestUtils.setTrustForwardedHeaders(true);
            // client tự gửi "X-Forwarded-For: 6.6.6.6", nginx nối thêm IP thật 203.0.113.7
            assertThat(RequestUtils.clientIp(req("10.0.0.2", "6.6.6.6, 203.0.113.7"))).isEqualTo("203.0.113.7");
        }

        @Test
        @DisplayName("BUG-P0-05 | ngoài dev mode (mode!=log) LoggingEmailService vẫn ghi NGUYÊN nội dung email (mật khẩu tạm, token xác thực) vào log")
        void emailBodyNotLoggedOutsideDevMode() {
            Logger logger = (Logger) LoggerFactory.getLogger(LoggingEmailService.class);
            ListAppender<ILoggingEvent> app = new ListAppender<>();
            app.start();
            logger.addAppender(app);
            try {
                new LoggingEmailService("smtp").send("staff@x.com", "Tài khoản", "Mật khẩu tạm: MatKhauTam1");
                assertThat(app.list).noneMatch(e -> e.getFormattedMessage().contains("MatKhauTam1"));
            } finally {
                logger.detachAppender(app);
            }
        }
    }
}
