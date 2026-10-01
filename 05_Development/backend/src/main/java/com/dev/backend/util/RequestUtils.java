package com.dev.backend.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * Tiện ích lấy thông tin request hiện tại (IP, User-Agent) — dùng cho audit log, consent log, rate limit.
 * Chỉ tin header X-Forwarded-For khi bật app.security.trust-forwarded-headers (đứng sau reverse proxy tin cậy),
 * nếu không kẻ tấn công có thể giả IP để né rate limit.
 */
public final class RequestUtils {

    private static volatile boolean trustForwardedHeaders = false;

    private RequestUtils() {
    }

    /** Gọi 1 lần lúc khởi động (xem AppSecurityProperties / cấu hình). */
    public static void setTrustForwardedHeaders(boolean trust) {
        trustForwardedHeaders = trust;
    }

    public static Optional<HttpServletRequest> currentRequest() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return Optional.of(sra.getRequest());
        }
        return Optional.empty();
    }

    public static String clientIp(HttpServletRequest request) {
        if (request == null) return null;
        if (trustForwardedHeaders) {
            // BUG-P0-04: lấy IP CUỐI của X-Forwarded-For = IP do reverse proxy tin cậy (1 tầng) ghi vào.
            // IP đầu chuỗi là giá trị client tự đặt được -> không dùng để rate limit / audit.
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                String[] parts = xff.split(",");
                String last = parts[parts.length - 1].trim();
                if (!last.isEmpty()) return truncate(last, 45);
            }
        }
        return truncate(request.getRemoteAddr(), 45);
    }

    /** IP của request hiện tại, null nếu không chạy trong HTTP request (job, test). */
    public static String currentClientIp() {
        return currentRequest().map(RequestUtils::clientIp).orElse(null);
    }

    public static String currentUserAgent() {
        return currentRequest().map(r -> truncate(r.getHeader("User-Agent"), 255)).orElse(null);
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
