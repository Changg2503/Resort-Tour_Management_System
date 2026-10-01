package com.dev.backend.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * BR-BIZ-03: refresh token nằm trong cookie HttpOnly (JS không đọc được -> chống XSS đánh cắp),
 * SameSite=Strict (chống CSRF), Path=/api/auth (chỉ gửi kèm các API xác thực), Secure ở prod (BR-LEGAL-07).
 */
@Component
public class RefreshCookieHelper {

    private final String name;
    private final String path;
    private final boolean secure;
    private final String sameSite;
    private final Duration maxAge;

    public RefreshCookieHelper(
            @Value("${app.security.refresh-cookie.name:refresh_token}") String name,
            @Value("${app.security.refresh-cookie.path:/api/auth}") String path,
            @Value("${app.security.refresh-cookie.secure:false}") boolean secure,
            @Value("${app.security.refresh-cookie.same-site:Strict}") String sameSite,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshTtlMs) {
        this.name = name;
        this.path = path;
        this.secure = secure;
        this.sameSite = sameSite;
        this.maxAge = Duration.ofMillis(refreshTtlMs);
    }

    /** Cookie chứa refresh token mới (Max-Age = 7 ngày). */
    public ResponseCookie build(String rawToken) {
        return base(rawToken).maxAge(maxAge).build();
    }

    /** Cookie xóa refresh token phía trình duyệt (Max-Age=0) — logout / refresh thất bại. */
    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    /** Đọc refresh token từ cookie của request (nếu có). */
    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return Optional.empty();
        for (Cookie c : cookies) {
            if (name.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                return Optional.of(c.getValue());
            }
        }
        return Optional.empty();
    }

    public String getName() {
        return name;
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(path);
    }
}
