package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.response.ForgotPasswordResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.JwtTokenProvider;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.validation.StrongPasswordValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC01 — quên mật khẩu: gửi mật khẩu tạm qua email, đăng nhập bằng mật khẩu tạm. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceImplPasswordResetTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 30, 21, 0);
    private static final String EMAIL = "khach@example.com";

    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private AuditLogService auditLogService;
    @Mock private EmailService emailService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private PlatformTransactionManager transactionManager;

    @InjectMocks
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService.setClock(Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$TEMP");
    }

    private static NguoiDung user(String role, UserStatus status) {
        NguoiDung u = NguoiDung.builder()
                .email(EMAIL)
                .fullName("Khách Test")
                .passwordHash("$2a$12$OLD")
                .status(status)
                .failedLoginCount(0)
                .mustChangePassword(false)
                .roles(new HashSet<>(Set.of(VaiTro.builder().code(role).build())))
                .build();
        u.setId("u-1");
        return u;
    }

    // ------------------------------------------------------------------ gửi mật khẩu tạm

    @Test
    void emailKhongTonTai_vanTraThongBaoChung_vanBam_khongGuiGi() {
        when(nguoiDungRepository.findByEmail("ai@example.com")).thenReturn(Optional.empty());

        ForgotPasswordResponse res = authService.forgotPassword(" AI@example.com ");

        assertThat(res.getMessage()).isEqualTo(AuthServiceImpl.MSG_FORGOT);
        verify(passwordEncoder).encode(anyString());   // cân bằng thời gian phản hồi
        verify(nguoiDungRepository, never()).save(any());
        verify(emailService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void khach_nhanMatKhauTamManh_luuHashHan30Phut_matKhauCuGiuNguyen() {
        NguoiDung u = user("GUEST", UserStatus.ACTIVE);
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(u));

        authService.forgotPassword(EMAIL);

        assertThat(u.getTempPasswordHash()).isEqualTo("$2a$12$TEMP");
        assertThat(u.getTempPasswordExpiresAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$OLD");        // mật khẩu cũ chưa bị đổi
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(2000)).send(eq(EMAIL), contains("Mật khẩu tạm"), body.capture());
        Matcher m = Pattern.compile("Mật khẩu tạm: (\\S+)").matcher(body.getValue());
        assertThat(m.find()).isTrue();
        assertThat(StrongPasswordValidator.isStrong(m.group(1))).isTrue();   // BR-BIZ-01
        verify(passwordEncoder).encode(m.group(1));                          // chỉ lưu hash của đúng mật khẩu đã gửi
        verify(auditLogService).logAs(eq("u-1"), eq("GUEST"), eq(AuditAction.PASSWORD_RESET_REQUESTED), any(), eq("u-1"), any());
    }

    @Test
    void yeuCauLienTiepTrong60Giay_khongGuiLan2() {
        NguoiDung u = user("GUEST", UserStatus.ACTIVE);
        u.setTempPasswordHash("$2a$12$PREV");
        u.setTempPasswordExpiresAt(NOW.plusMinutes(30).minusSeconds(10));   // vừa gửi 10 giây trước
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(u));

        authService.forgotPassword(EMAIL);

        assertThat(u.getTempPasswordHash()).isEqualTo("$2a$12$PREV");
        verify(nguoiDungRepository, never()).save(any());
    }

    @Test
    void nhanVien_khongCapMatKhauTam_chiBaoLienHeQuanTri() {
        NguoiDung u = user("RECEPTIONIST", UserStatus.ACTIVE);
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(u));

        authService.forgotPassword(EMAIL);

        assertThat(u.getTempPasswordHash()).isNull();
        verify(emailService, timeout(2000)).send(eq(EMAIL), anyString(), contains("liên hệ quản trị viên"));
    }

    @Test
    void taiKhoanBiKhoaHan_khongGuiGi() {
        NguoiDung u = user("GUEST", UserStatus.LOCKED);
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(u));

        authService.forgotPassword(EMAIL);

        assertThat(u.getTempPasswordHash()).isNull();
        verify(auditLogService, never()).logAs(any(), any(), eq(AuditAction.PASSWORD_RESET_REQUESTED), any(), any(), any());
    }

    // ------------------------------------------------------------------ đăng nhập bằng mật khẩu tạm

    private NguoiDung userCoMatKhauTam(UserStatus status, LocalDateTime hetHan) {
        NguoiDung u = user("GUEST", status);
        u.setTempPasswordHash("$2a$12$TEMP");
        u.setTempPasswordExpiresAt(hetHan);
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(u));
        when(nguoiDungRepository.findForUpdateByEmail(EMAIL)).thenReturn(Optional.of(u));
        when(passwordEncoder.matches("TamAbc123", "$2a$12$OLD")).thenReturn(false);
        when(passwordEncoder.matches("TamAbc123", "$2a$12$TEMP")).thenReturn(true);
        when(passwordEncoder.matches("CuXyz123", "$2a$12$OLD")).thenReturn(true);
        return u;
    }

    @Test
    void dangNhapBangMatKhauTam_thayMatKhauCu_batDoiMatKhau_thuHoiPhien_kichHoatEmail() {
        NguoiDung u = userCoMatKhauTam(UserStatus.PENDING_VERIFICATION, NOW.plusMinutes(5));

        AuthServiceImpl.LoginResult kq = authService.login(new LoginRequest(EMAIL, "TamAbc123"));

        assertThat(kq.response().isMustChangePassword()).isTrue();
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$TEMP");
        assertThat(u.getTempPasswordHash()).isNull();
        assertThat(u.getTempPasswordExpiresAt()).isNull();
        assertThat(u.getMustChangePassword()).isTrue();
        assertThat(u.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(u.getEmailVerifiedAt()).isEqualTo(NOW);
        verify(refreshTokenService).revokeAllForUser("u-1");
        verify(auditLogService).logAs(eq("u-1"), eq("GUEST"), eq(AuditAction.PASSWORD_RESET_COMPLETED), any(), eq("u-1"), any());
    }

    @Test
    void nhoLaiMatKhauCu_vanDangNhapDuoc_matKhauTamHetHieuLuc() {
        NguoiDung u = userCoMatKhauTam(UserStatus.ACTIVE, NOW.plusMinutes(5));

        AuthServiceImpl.LoginResult kq = authService.login(new LoginRequest(EMAIL, "CuXyz123"));

        assertThat(kq.response().isMustChangePassword()).isFalse();
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$OLD");
        assertThat(u.getTempPasswordHash()).isNull();
        verify(refreshTokenService, never()).revokeAllForUser(anyString());
    }

    @Test
    void matKhauTamHetHan_tra401_vaDemSai() {
        NguoiDung u = userCoMatKhauTam(UserStatus.ACTIVE, NOW.minusSeconds(1));

        assertThatThrownBy(() -> authService.login(new LoginRequest(EMAIL, "TamAbc123")))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$OLD");
        assertThat(u.getFailedLoginCount()).isEqualTo(1);
    }
}
