package com.dev.backend.security;

import com.dev.backend.exception.customize.CommonException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * UC03 bước 5: nhân viên đang dùng mật khẩu tạm (mustChangePassword=true) chỉ được gọi
 * GET /api/user/me, POST /api/user/me/change-password và /api/auth/** (logout, refresh...).
 * Mọi API khác -> 403 {code:403, msg:"...", data:"PASSWORD_CHANGE_REQUIRED"}.
 * Cờ được nạp lại từ DB mỗi request (JwtAuthenticationFilter) nên đổi mật khẩu xong có hiệu lực ngay.
 */
@Component
public class MustChangePasswordInterceptor implements HandlerInterceptor {

    public static final String ERROR_CODE = "PASSWORD_CHANGE_REQUIRED";
    public static final String MESSAGE = "Bạn phải đổi mật khẩu tạm trước khi tiếp tục";

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        boolean mustChange = SecurityUtils.currentUser()
                .map(CustomUserDetails::isMustChangePassword)
                .orElse(false);
        if (!mustChange || isAllowed(request.getMethod(), pathOf(request))) {
            return true;
        }
        // Ném exception -> GlobalExceptionHandler trả 403 + BaseResponse
        CommonException ex = new CommonException(HttpStatus.FORBIDDEN, MESSAGE);
        ex.setData(ERROR_CODE);
        throw ex;
    }

    /** Các API vẫn cho phép khi đang phải đổi mật khẩu. */
    static boolean isAllowed(String method, String path) {
        if ("OPTIONS".equalsIgnoreCase(method)) return true;
        if (path.equals("/api/auth") || path.startsWith("/api/auth/")) return true;
        if ("GET".equalsIgnoreCase(method) && path.equals("/api/user/me")) return true;
        return "POST".equalsIgnoreCase(method) && path.equals("/api/user/me/change-password");
    }

    private static String pathOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        String path = (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) ? uri.substring(ctx.length()) : uri;
        // bỏ dấu "/" cuối để "/api/user/me/" không lách được
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }
}
