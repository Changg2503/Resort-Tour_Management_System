package com.dev.backend.service;

import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.request.RegisterRequest;
import com.dev.backend.dto.response.LoginResponse;
import com.dev.backend.dto.response.RegisterResponse;
import com.dev.backend.dto.response.ForgotPasswordResponse;
import com.dev.backend.dto.response.ResendVerificationResponse;
import com.dev.backend.dto.response.VerifyEmailResponse;

/**
 * UC01 — nghiệp vụ xác thực (đăng ký, xác thực email, đăng nhập, refresh, đăng xuất).
 * Lỗi nghiệp vụ ném CommonException(HttpStatus, msg) -> GlobalExceptionHandler trả đúng HTTP status.
 */
public interface AuthService {

    /** 201: tạo tài khoản PENDING_VERIFICATION, gửi link xác thực. KHÔNG cấp JWT (BR-BIZ-04). */
    RegisterResponse register(RegisterRequest request);

    /** 400 token sai / đã dùng; 410 hết hạn. */
    VerifyEmailResponse verifyEmail(String rawToken);

    /** Luôn thành công (chống dò email); chỉ sinh token mới khi user đang PENDING_VERIFICATION. */
    ResendVerificationResponse resendVerification(String email);

    /**
     * Quên mật khẩu: gửi mật khẩu tạm ngẫu nhiên qua email (chỉ tài khoản khách). Luôn cùng thông báo,
     * không lộ email tồn tại. Đăng nhập bằng mật khẩu tạm -> bắt buộc đổi mật khẩu.
     */
    ForgotPasswordResponse forgotPassword(String email);

    /** 401 sai thông tin; 423 đang khóa; 403 chưa xác thực / bị vô hiệu hóa. */
    LoginResult login(LoginRequest request);

    /** Xoay vòng refresh token (cookie). 401 nếu thiếu/sai/hết hạn/đã thu hồi. */
    LoginResult refresh(String rawRefreshToken);

    /** Blacklist access token (nếu có) + thu hồi refresh token (nếu có). Không bao giờ lỗi. */
    void logout(String accessToken, String rawRefreshToken);

    /** Kết quả đăng nhập: body trả client + refresh token gốc để controller đặt vào cookie HttpOnly. */
    record LoginResult(LoginResponse response, String refreshToken) {
    }
}
