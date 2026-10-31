package com.dev.backend.controller;

import com.dev.backend.dto.request.ForgotPasswordRequest;
import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.request.RegisterRequest;
import com.dev.backend.dto.request.ResendVerificationRequest;
import com.dev.backend.dto.request.VerifyEmailRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.ForgotPasswordResponse;
import com.dev.backend.dto.response.LoginResponse;
import com.dev.backend.dto.response.RegisterResponse;
import com.dev.backend.dto.response.ResendVerificationResponse;
import com.dev.backend.dto.response.VerifyEmailResponse;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.security.RefreshCookieHelper;
import com.dev.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * UC01 — /api/auth/** (permitAll trong SecurityConfig, rate limit 100 req/phút/IP — BR-TECH-01).
 * Refresh token chỉ đi qua cookie HttpOnly (BR-BIZ-03), không bao giờ nằm trong body.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "UC01 — Đăng ký, xác thực email, đăng nhập, quên mật khẩu, refresh, đăng xuất")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieHelper refreshCookieHelper;

    @Operation(summary = "Đăng ký tài khoản khách (201, chưa cấp JWT — cần xác thực email)")
    @PostMapping("/register")
    public ResponseEntity<BaseResponse<RegisterResponse>> register(@Valid @RequestBody RegisterRequest request) {
        RegisterResponse data = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.<RegisterResponse>builder()
                .code(201)
                .msg(data.getMessage())
                .data(data)
                .build());
    }

    @Operation(summary = "Xác thực email bằng token trong link (400 sai, 410 hết hạn)")
    @PostMapping("/verify-email")
    public ResponseEntity<BaseResponse<VerifyEmailResponse>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        VerifyEmailResponse data = authService.verifyEmail(request.getToken());
        return ResponseEntity.ok(BaseResponse.<VerifyEmailResponse>builder()
                .code(200)
                .msg("Xác thực email thành công, bạn có thể đăng nhập")
                .data(data)
                .build());
    }

    @Operation(summary = "Gửi lại email xác thực (luôn 200, không tiết lộ email có tồn tại)")
    @PostMapping("/resend-verification")
    public ResponseEntity<BaseResponse<ResendVerificationResponse>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request) {
        ResendVerificationResponse data = authService.resendVerification(request.getEmail());
        return ResponseEntity.ok(BaseResponse.<ResendVerificationResponse>builder()
                .code(200)
                .msg(data.getMessage())
                .data(data)
                .build());
    }

    @Operation(summary = "Quên mật khẩu: gửi mật khẩu tạm ngẫu nhiên tới email (luôn 200, không tiết lộ email có tồn tại)")
    @PostMapping("/forgot-password")
    public ResponseEntity<BaseResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        ForgotPasswordResponse data = authService.forgotPassword(request.getEmail());
        return ResponseEntity.ok(BaseResponse.<ForgotPasswordResponse>builder()
                .code(200)
                .msg(data.getMessage())
                .data(data)
                .build());
    }

    @Operation(summary = "Đăng nhập: access token trong body, refresh token trong cookie HttpOnly")
    @PostMapping("/login")
    public ResponseEntity<BaseResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookieHelper.build(result.refreshToken()).toString())
                .body(BaseResponse.<LoginResponse>builder()
                        .code(200)
                        .msg("Đăng nhập thành công")
                        .data(result.response())
                        .build());
    }

    @Operation(summary = "Cấp access token mới từ cookie refresh_token (rotation)")
    @PostMapping("/refresh")
    public ResponseEntity<BaseResponse<LoginResponse>> refresh(HttpServletRequest request) {
        String raw = refreshCookieHelper.read(request).orElse(null);
        try {
            if (raw == null) {   // không có cookie -> 401 ngay, không chạm DB
                throw new CommonException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại");
            }
            AuthService.LoginResult result = authService.refresh(raw);
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, refreshCookieHelper.build(result.refreshToken()).toString())
                    .body(BaseResponse.<LoginResponse>builder()
                            .code(200)
                            .msg("Làm mới phiên đăng nhập thành công")
                            .data(result.response())
                            .build());
        } catch (CommonException ex) {
            // 401 + xóa cookie hỏng/đã thu hồi để trình duyệt không gửi lại
            HttpStatus status = ex.getHttpStatus() != null ? ex.getHttpStatus() : HttpStatus.UNAUTHORIZED;
            return ResponseEntity.status(status)
                    .header(HttpHeaders.SET_COOKIE, refreshCookieHelper.clear().toString())
                    .body(BaseResponse.error(status.value(), ex.getMessage()));
        }
    }

    @Operation(summary = "Đăng xuất: blacklist access token + thu hồi refresh token + xóa cookie (luôn 200)")
    @PostMapping("/logout")
    public ResponseEntity<BaseResponse<Void>> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            HttpServletRequest request) {
        String accessToken = (authHeader != null && authHeader.startsWith("Bearer ")) ? authHeader.substring(7) : null;
        authService.logout(accessToken, refreshCookieHelper.read(request).orElse(null));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookieHelper.clear().toString())
                .body(BaseResponse.<Void>builder().code(200).msg("Đăng xuất thành công").build());
    }
}
