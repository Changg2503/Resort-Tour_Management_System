package com.dev.backend.security;

import com.dev.backend.exception.customize.CommonException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Optional;

/**
 * Lấy người dùng đang đăng nhập từ SecurityContext (do JwtAuthenticationFilter thiết lập).
 * QUY TẮC CHỐNG IDOR: mọi API "của tôi" phải lấy danh tính từ đây, KHÔNG lấy id/email từ body/path.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<CustomUserDetails> currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof CustomUserDetails cud) {
            return Optional.of(cud);
        }
        return Optional.empty();
    }

    /** Ném 401 nếu chưa đăng nhập. */
    public static CustomUserDetails requireCurrentUser() {
        return currentUser().orElseThrow(() ->
                new CommonException(HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập"));
    }

    public static Optional<String> currentUserId() {
        return currentUser().map(CustomUserDetails::getId);
    }

    /** roleCodes không có tiền tố ROLE_, ví dụ hasAnyRole("ADMIN", "MANAGER"). */
    public static boolean hasAnyRole(String... roleCodes) {
        return currentUser().map(u -> u.getAuthorities().stream()
                        .anyMatch(a -> Arrays.stream(roleCodes).anyMatch(r -> a.getAuthority().equals("ROLE_" + r))))
                .orElse(false);
    }

    /** Vai trò đầu tiên (hệ thống chỉ cho 1 vai trò/tài khoản — BR-BIZ-05), không có tiền tố ROLE_. */
    public static Optional<String> currentRole() {
        return currentUser().flatMap(u -> u.getAuthorities().stream().findFirst())
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""));
    }
}
