package com.dev.backend.devC;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.request.RegisterRequest;
import com.dev.backend.dto.response.RegisterResponse;
import com.dev.backend.dto.response.VerifyEmailResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.NguoiDungMapper;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.VaiTroRepository;
import com.dev.backend.security.JwtTokenProvider;
import com.dev.backend.security.TokenBlacklistService;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.AuthService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.mockito.InOrder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Dev C — UC01: khóa tài khoản 5/10 lần (BR-BIZ-02), xác thực email (BR-BIZ-04), đăng ký không cấp JWT. */
class AuthServiceDevCTest {

    private static final String EMAIL = "khach@example.com";
    private static final String PASSWORD = "Correct123";

    private NguoiDungRepository nguoiDungRepository;
    private VaiTroRepository vaiTroRepository;
    private RefreshTokenService refreshTokenService;
    private AuditLogService auditLogService;
    private EmailService emailService;
    private JwtTokenProvider jwtTokenProvider;
    private AuthServiceImpl service;
    private MutableClock clock;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private NguoiDung user;
    private PlatformTransactionManager txManager;

    @BeforeEach
    void setUp() {
        nguoiDungRepository = mock(NguoiDungRepository.class);
        vaiTroRepository = mock(VaiTroRepository.class);
        refreshTokenService = mock(RefreshTokenService.class);
        auditLogService = mock(AuditLogService.class);
        emailService = mock(EmailService.class);
        txManager = mock(PlatformTransactionManager.class);
        jwtTokenProvider = spy(new JwtTokenProvider("0123456789abcdef0123456789abcdef-devC-test", 900_000, 604_800_000));
        service = new AuthServiceImpl(nguoiDungRepository, vaiTroRepository, encoder, mock(NguoiDungMapper.class),
                jwtTokenProvider, new TokenBlacklistService(), refreshTokenService, auditLogService, emailService, txManager);
        clock = new MutableClock(Instant.parse("2026-09-24T03:00:00Z"));
        service.setClock(clock);

        VaiTro guest = VaiTro.builder().code("GUEST").name("Khách").build();
        guest.setId("role-guest");
        user = NguoiDung.builder().email(EMAIL).fullName("Khách A").passwordHash(encoder.encode(PASSWORD))
                .status(UserStatus.ACTIVE).roles(new HashSet<>(Set.of(guest))).build();
        user.setId("user-1");
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(nguoiDungRepository.findForUpdateByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(nguoiDungRepository.save(any(NguoiDung.class))).thenAnswer(i -> i.getArgument(0));
        when(refreshTokenService.issue(any())).thenReturn("raw-refresh");
        when(vaiTroRepository.findByCode("GUEST")).thenReturn(Optional.of(guest));
    }

    private CommonException loginFail(String password) {
        return catchThrowableOfType(CommonException.class,
                () -> service.login(new LoginRequest(EMAIL, password)));
    }

    @Test
    void wrongPassword_fourTimes_returns401_noLock() {
        for (int i = 1; i <= 4; i++) {
            CommonException ex = loginFail("Wrong1234");
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(ex.getMessage()).isEqualTo("Email hoặc mật khẩu không đúng");
        }
        assertThat(user.getFailedLoginCount()).isEqualTo(4);
        assertThat(user.getLockedUntil()).isNull();
        verify(emailService, never()).send(any(), any(), any());
    }

    @Test
    void fifthWrong_tempLock15Minutes_emailAndAudit_thenLocked423EvenWithCorrectPassword() {
        for (int i = 1; i <= 4; i++) loginFail("Wrong1234");
        CommonException fifth = loginFail("Wrong1234");
        assertThat(fifth.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(fifth.getData()).isEqualTo(AuthServiceImpl.CODE_ACCOUNT_TEMP_LOCKED);
        assertThat(user.getFailedLoginCount()).isEqualTo(5);
        assertThat(user.getLockedUntil()).isEqualTo(LocalDateTime.now(clock).plusMinutes(15));
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(emailService, times(1)).send(eq(EMAIL), contains("tạm khóa"), anyString());   // EF01-B
        verify(auditLogService).logAs(eq("user-1"), any(), eq(AuditAction.ACCOUNT_TEMP_LOCKED), eq("NGUOI_DUNG"), eq("user-1"), anyString());

        // Đang khóa: mật khẩu đúng vẫn 423, không cấp token
        CommonException locked = loginFail(PASSWORD);
        assertThat(locked.getHttpStatus()).isEqualTo(HttpStatus.LOCKED);
        assertThat(locked.getMessage()).startsWith("Tài khoản tạm khóa do đăng nhập sai nhiều lần. Thử lại sau ");
        assertThat(locked.getMessage()).endsWith(user.getLockedUntil().toLocalTime().toString().substring(0, 5));
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void afterTempLockExpires_counterContinues_tenthWrongLocksPermanently() {
        for (int i = 1; i <= 5; i++) loginFail("Wrong1234");
        clock.advance(Duration.ofMinutes(16));
        for (int i = 6; i <= 9; i++) {
            CommonException ex = loginFail("Wrong1234");
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }
        assertThat(user.getFailedLoginCount()).isEqualTo(9);   // không reset về 0 khi hết khóa tạm
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);

        CommonException tenth = loginFail("Wrong1234");
        assertThat(tenth.getData()).isEqualTo(AuthServiceImpl.CODE_ACCOUNT_LOCKED);
        assertThat(user.getStatus()).isEqualTo(UserStatus.LOCKED);
        verify(auditLogService).logAs(eq("user-1"), any(), eq(AuditAction.ACCOUNT_LOCKED), eq("NGUOI_DUNG"), eq("user-1"), anyString());
        verify(refreshTokenService).revokeAllForUser("user-1");

        // LOCKED: chỉ Admin mở, kể cả mật khẩu đúng và sau nhiều giờ
        clock.advance(Duration.ofHours(5));
        CommonException locked = loginFail(PASSWORD);
        assertThat(locked.getHttpStatus()).isEqualTo(HttpStatus.LOCKED);
        assertThat(locked.getMessage()).isEqualTo("Tài khoản đã bị khóa, vui lòng liên hệ quản trị viên");
    }

    @Test
    void correctPasswordAfterTempLockExpires_resetsCounter_andIssuesTokens() {
        for (int i = 1; i <= 5; i++) loginFail("Wrong1234");
        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        AuthService.LoginResult result = service.login(new LoginRequest("  KHACH@Example.com ", PASSWORD));

        assertThat(user.getFailedLoginCount()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        assertThat(user.getLastLoginAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(result.refreshToken()).isEqualTo("raw-refresh");
        assertThat(result.response().getTokenType()).isEqualTo("Bearer");
        assertThat(result.response().getExpiresIn()).isEqualTo(900);
        assertThat(result.response().getVaiTro()).containsExactly("GUEST");
        assertThat(jwtTokenProvider.validateAccessToken(result.response().getAccessToken())).isTrue();
        verify(auditLogService).logAs(eq("user-1"), eq("GUEST"), eq(AuditAction.LOGIN_SUCCESS), eq("NGUOI_DUNG"), eq("user-1"), isNull());
    }

    @Test
    void successfulLogin_rehashesLegacyLowCostHash() {
        // BR-BIZ-01: hash cũ cost thấp hơn cấu hình -> băm lại khi đăng nhập đúng
        BCryptPasswordEncoder stronger = new BCryptPasswordEncoder(5);
        AuthServiceImpl s2 = new AuthServiceImpl(nguoiDungRepository, vaiTroRepository, stronger, mock(NguoiDungMapper.class),
                jwtTokenProvider, new TokenBlacklistService(), refreshTokenService, auditLogService, emailService, txManager);
        String legacy = user.getPasswordHash();   // cost 4
        s2.login(new LoginRequest(EMAIL, PASSWORD));
        assertThat(user.getPasswordHash()).isNotEqualTo(legacy).startsWith("$2a$05$");
        assertThat(stronger.matches(PASSWORD, user.getPasswordHash())).isTrue();
    }

    @Test
    void unknownEmail_returnsSame401() {
        when(nguoiDungRepository.findByEmail("khong-co@example.com")).thenReturn(Optional.empty());
        CommonException ex = catchThrowableOfType(CommonException.class,
                () -> service.login(new LoginRequest("khong-co@example.com", PASSWORD)));
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ex.getMessage()).isEqualTo("Email hoặc mật khẩu không đúng");
        verify(auditLogService).logAs(isNull(), isNull(), eq(AuditAction.LOGIN_FAILED), eq("NGUOI_DUNG"), isNull(), argThat(d -> !d.contains("@")));
    }

    @Test
    void pendingVerification_correctPassword_returns403() {
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        CommonException ex = loginFail(PASSWORD);
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ex.getMessage()).isEqualTo("Tài khoản chưa xác thực email");
        assertThat(ex.getData()).isEqualTo(AuthServiceImpl.CODE_EMAIL_NOT_VERIFIED);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void disabledAccount_correctPassword_returns403() {
        user.setStatus(UserStatus.DISABLED);
        assertThat(loginFail(PASSWORD).getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void wrongPassword_updatesCounterInShortLockedTransaction_committedDespite401() {
        // BR-BIZ-02: BCrypt chạy TRƯỚC khi khóa dòng; cập nhật bộ đếm trong transaction ghi được COMMIT rồi mới ném 401
        PasswordEncoder spyEncoder = spy(encoder);
        AuthServiceImpl s2 = new AuthServiceImpl(nguoiDungRepository, vaiTroRepository, spyEncoder, mock(NguoiDungMapper.class),
                jwtTokenProvider, new TokenBlacklistService(), refreshTokenService, auditLogService, emailService, txManager);
        assertThat(catchThrowableOfType(CommonException.class, () -> s2.login(new LoginRequest(EMAIL, "Wrong1234"))))
                .isNotNull();

        InOrder order = inOrder(spyEncoder, nguoiDungRepository, txManager);
        order.verify(spyEncoder).matches(eq("Wrong1234"), anyString());
        order.verify(txManager).getTransaction(argThat(d -> !d.isReadOnly()));
        order.verify(nguoiDungRepository).findForUpdateByEmail(EMAIL);
        order.verify(nguoiDungRepository).save(user);
        order.verify(txManager).commit(any());
        verify(txManager, never()).rollback(any());
        assertThat(user.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    void concurrentLockWhileComparingPassword_isRespected() {
        // Request khác vừa khóa tạm tài khoản sau bước đọc -> mật khẩu đúng vẫn 423, bộ đếm không tăng
        NguoiDung lockedNow = NguoiDung.builder().email(EMAIL).passwordHash(user.getPasswordHash()).status(UserStatus.ACTIVE)
                .failedLoginCount(5).lockedUntil(LocalDateTime.now(clock).plusMinutes(15)).roles(user.getRoles()).build();
        lockedNow.setId("user-1");
        when(nguoiDungRepository.findForUpdateByEmail(EMAIL)).thenReturn(Optional.of(lockedNow));
        CommonException ex = loginFail(PASSWORD);
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.LOCKED);
        assertThat(lockedNow.getFailedLoginCount()).isEqualTo(5);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void refresh_commitsRevocationEvenWhenThrowing() throws Exception {
        Transactional tx = AuthServiceImpl.class.getMethod("refresh", String.class).getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.noRollbackFor()).contains(CommonException.class);
    }

    @Test
    void register_createsPendingUser_hashesVerificationToken_noJwt() {
        when(nguoiDungRepository.existsByEmail("moi@example.com")).thenReturn(false);
        when(emailService.isDevMode()).thenReturn(true);

        RegisterResponse res = service.register(RegisterRequest.builder()
                .email(" Moi@Example.COM ").password("Abcdef12").fullName(" Nguyễn Văn Mới ").phone("").build());

        org.mockito.ArgumentCaptor<NguoiDung> captor = org.mockito.ArgumentCaptor.forClass(NguoiDung.class);
        verify(nguoiDungRepository).saveAndFlush(captor.capture());
        NguoiDung saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("moi@example.com");            // BR-DATA-07
        assertThat(saved.getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(saved.getPasswordHash()).startsWith("$2a$").isNotEqualTo("Abcdef12");
        assertThat(saved.getPhone()).isNull();
        assertThat(saved.getVerificationExpiresAt()).isEqualTo(LocalDateTime.now(clock).plusHours(24));

        String rawToken = res.getDevVerificationLink().substring(res.getDevVerificationLink().indexOf("token=") + 6);
        assertThat(rawToken).matches("[A-Za-z0-9_-]{43}");                     // 32 byte base64url
        assertThat(saved.getVerificationToken()).isEqualTo(CryptoService.sha256Hex(rawToken)).isNotEqualTo(rawToken);
        assertThat(res.getDevVerificationLink()).startsWith("http://localhost:5173/verify-email?token=");
        verify(jwtTokenProvider, never()).generateAccessToken(any());
        verify(refreshTokenService, never()).issue(any());
        verify(emailService).send(eq("moi@example.com"), anyString(), contains(rawToken));
        verify(auditLogService).logAs(any(), eq("GUEST"), eq(AuditAction.REGISTER), eq("NGUOI_DUNG"), any(), isNull());
    }

    @Test
    void register_emailServiceFails_stillSucceeds() {
        when(nguoiDungRepository.existsByEmail(anyString())).thenReturn(false);
        doThrow(new RuntimeException("SMTP down")).when(emailService).send(any(), any(), any());
        RegisterResponse res = service.register(RegisterRequest.builder()
                .email("x@example.com").password("Abcdef12").fullName("X").build());
        assertThat(res.getMessage()).contains("gửi lại");                       // EF01-C
        assertThat(res.getDevVerificationLink()).isNull();                       // không phải dev mode
    }

    @Test
    void register_duplicateEmail_409() {
        when(nguoiDungRepository.existsByEmail(EMAIL)).thenReturn(true);
        assertThatThrownBy(() -> service.register(RegisterRequest.builder()
                .email("KHACH@example.com").password("Abcdef12").fullName("A").build()))
                .isInstanceOfSatisfying(CommonException.class, ex -> {
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo("Email đã được sử dụng");
                });
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifyEmail_validActivates_expiredReturns410_unknownReturns400() {
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setVerificationToken(CryptoService.sha256Hex("tok"));
        user.setVerificationExpiresAt(LocalDateTime.now(clock).plusHours(1));
        when(nguoiDungRepository.findOne(any(Specification.class))).thenReturn(Optional.of(user));

        clock.advance(Duration.ofHours(2));
        CommonException expired = catchThrowableOfType(CommonException.class, () -> service.verifyEmail("tok"));
        assertThat(expired.getHttpStatus()).isEqualTo(HttpStatus.GONE);
        assertThat(expired.getMessage()).isEqualTo("Link xác thực đã hết hạn, vui lòng yêu cầu gửi lại");

        user.setVerificationExpiresAt(LocalDateTime.now(clock).plusHours(1));
        VerifyEmailResponse ok = service.verifyEmail("tok");
        assertThat(ok.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getEmailVerifiedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(user.getVerificationToken()).isNull();
        verify(auditLogService).logAs(eq("user-1"), any(), eq(AuditAction.EMAIL_VERIFIED), eq("NGUOI_DUNG"), eq("user-1"), any());

        when(nguoiDungRepository.findOne(any(Specification.class))).thenReturn(Optional.empty());
        assertThat(catchThrowableOfType(CommonException.class, () -> service.verifyEmail("sai")).getHttpStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void resendVerification_alwaysGenericMessage() {
        when(nguoiDungRepository.findByEmail("khong-co@example.com")).thenReturn(Optional.empty());
        String unknown = service.resendVerification("khong-co@example.com").getMessage();
        String active = service.resendVerification(EMAIL).getMessage();   // user ACTIVE -> không gửi
        assertThat(unknown).isEqualTo(active);
        verify(emailService, never()).send(any(), any(), any());

        user.setStatus(UserStatus.PENDING_VERIFICATION);
        assertThat(service.resendVerification(EMAIL).getMessage()).isEqualTo(unknown);
        assertThat(user.getVerificationToken()).hasSize(64);
        verify(emailService).send(eq(EMAIL), anyString(), anyString());
    }

    @Test
    void resendVerification_cooldown60s_andMax5PerHour() {
        // W1-m4: chống spam hộp thư; bị chặn vẫn trả cùng thông báo 200
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setVerificationExpiresAt(LocalDateTime.now(clock).plusHours(24));   // vừa đăng ký xong
        when(nguoiDungRepository.findByEmail("khong-co@example.com")).thenReturn(Optional.empty());
        String generic = service.resendVerification("khong-co@example.com").getMessage();
        String msg = service.resendVerification(EMAIL).getMessage();
        assertThat(msg).isEqualTo(generic);
        verify(emailService, never()).send(any(), any(), any());                  // trong 60s -> không gửi

        for (int i = 0; i < 8; i++) {
            clock.advance(Duration.ofSeconds(61));
            assertThat(service.resendVerification(EMAIL).getMessage()).isEqualTo(msg);
        }
        verify(emailService, times(5)).send(eq(EMAIL), anyString(), anyString());   // tối đa 5 lần/giờ

        clock.advance(Duration.ofHours(1));
        service.resendVerification(EMAIL);
        verify(emailService, times(6)).send(eq(EMAIL), anyString(), anyString());
    }

    @Test
    void refresh_disabledUser_revokesAllAnd401() {
        user.setStatus(UserStatus.DISABLED);
        when(refreshTokenService.rotate("rt")).thenReturn(new RefreshTokenService.RotationResult(user, "rt2"));
        CommonException ex = catchThrowableOfType(CommonException.class, () -> service.refresh("rt"));
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(refreshTokenService).revokeAllForUser("user-1");
    }

    @Test
    void logout_blacklistsAccessToken_andRevokesRefresh() {
        String access = service.login(new LoginRequest(EMAIL, PASSWORD)).response().getAccessToken();
        service.logout(access, "raw-refresh");
        verify(refreshTokenService).revoke("raw-refresh");
        verify(auditLogService).logAs(eq("user-1"), any(), eq(AuditAction.LOGOUT), eq("NGUOI_DUNG"), eq("user-1"), any());
        // không có token vẫn không lỗi
        service.logout(null, null);
    }
}
