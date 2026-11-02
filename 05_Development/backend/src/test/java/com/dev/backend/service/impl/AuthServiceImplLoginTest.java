package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.request.RegisterRequest;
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
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC01 Đăng ký &amp; Đăng nhập bảo mật — Module 1
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-01 (BCrypt), BR-BIZ-02 (khóa 5/10 lần sai), BR-BIZ-03 (refresh token), BR-BIZ-04 (xác thực email), BR-DATA-07
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceImplLoginTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 31, 9, 0);
    private static final String EMAIL = "khach@example.com";

    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private VaiTroRepository vaiTroRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private NguoiDungMapper nguoiDungMapper;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TokenBlacklistService tokenBlacklistService;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private AuditLogService auditLogService;
    @Mock private EmailService emailService;
    @Mock private PlatformTransactionManager transactionManager;

    @InjectMocks private AuthServiceImpl authService;

    private NguoiDung user;

    @BeforeEach
    void setUp() {
        authService.setClock(Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE));
        user = NguoiDung.builder().email(EMAIL).fullName("Khách Test").passwordHash("$2a$12$HASH")
                .status(UserStatus.ACTIVE).failedLoginCount(0).mustChangePassword(false)
                .roles(new HashSet<>(Set.of(VaiTro.builder().code("GUEST").build()))).build();
        user.setId("u-1");
        when(nguoiDungRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(nguoiDungRepository.findForUpdateByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Dung@12345", "$2a$12$HASH")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$NEW");
        when(refreshTokenService.issue(any())).thenReturn("refresh-raw");
        when(jwtTokenProvider.generateAccessToken(any())).thenReturn("access-jwt");
    }

    // ───────────────────────── Đăng nhập ─────────────────────────

    @Test
    void dangNhap_emailKhongTonTai_401_vanChayBcryptDeCanBangThoiGian() {
        when(nguoiDungRepository.findByEmail("ai@example.com")).thenReturn(Optional.empty());

        assertStatus(() -> authService.login(login("ai@example.com", "x")), HttpStatus.UNAUTHORIZED);
        verify(passwordEncoder).matches(eq("x"), anyString());
    }

    @Test
    void dangNhap_dung_resetBoDemCapTokenVaGhiLog() {
        user.setFailedLoginCount(3);

        var res = authService.login(login(" Khach@Example.com ", "Dung@12345"));

        assertThat(res.refreshToken()).isEqualTo("refresh-raw");
        assertThat(user.getFailedLoginCount()).isZero();
        assertThat(user.getLastLoginAt()).isEqualTo(NOW);
        verify(auditLogService).logAs(eq("u-1"), eq("GUEST"), eq(AuditAction.LOGIN_SUCCESS), anyString(), eq("u-1"), any());
    }

    @Test
    void dangNhap_sai1Lan_401VaTangBoDem() {
        assertStatus(() -> authService.login(login(EMAIL, "sai")), HttpStatus.UNAUTHORIZED);

        assertThat(user.getFailedLoginCount()).isEqualTo(1);
        assertThat(user.getLockedUntil()).isNull();
    }

    @Test
    void dangNhap_saiLanThu5_khoaTam15PhutVaGuiEmailCanhBao() {
        user.setFailedLoginCount(4);

        assertThatThrownBy(() -> authService.login(login(EMAIL, "sai"))).isInstanceOfSatisfying(CommonException.class, ex -> {
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(ex.getData()).isEqualTo(AuthServiceImpl.CODE_ACCOUNT_TEMP_LOCKED);
        });
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plusMinutes(15));
        verify(emailService).send(eq(EMAIL), contains("tạm khóa"), anyString());
    }

    @Test
    void dangNhap_trongThoiGianKhoaTam_423KeCaKhiDungMatKhau() {
        user.setLockedUntil(NOW.plusMinutes(5));

        assertStatus(() -> authService.login(login(EMAIL, "Dung@12345")), HttpStatus.LOCKED);
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void dangNhap_saiLanThu10_khoaHanThuHoiMoiPhien() {
        user.setFailedLoginCount(9);

        assertThatThrownBy(() -> authService.login(login(EMAIL, "sai"))).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getData()).isEqualTo(AuthServiceImpl.CODE_ACCOUNT_LOCKED));
        assertThat(user.getStatus()).isEqualTo(UserStatus.LOCKED);
        verify(refreshTokenService).revokeAllForUser("u-1");
    }

    @Test
    void dangNhap_taiKhoanLocked_423() {
        user.setStatus(UserStatus.LOCKED);

        assertStatus(() -> authService.login(login(EMAIL, "Dung@12345")), HttpStatus.LOCKED);
    }

    @Test
    void dangNhap_chuaXacThucEmail_403EmailNotVerified() {
        user.setStatus(UserStatus.PENDING_VERIFICATION);

        assertThatThrownBy(() -> authService.login(login(EMAIL, "Dung@12345"))).isInstanceOfSatisfying(CommonException.class, ex -> {
            assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(ex.getData()).isEqualTo(AuthServiceImpl.CODE_EMAIL_NOT_VERIFIED);
        });
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void dangNhap_taiKhoanBiVoHieuHoa_403() {
        user.setStatus(UserStatus.DISABLED);

        assertStatus(() -> authService.login(login(EMAIL, "Dung@12345")), HttpStatus.FORBIDDEN);
    }

    @Test
    void dangNhap_hashCuCostThap_bamLaiCost12() {
        when(passwordEncoder.upgradeEncoding("$2a$12$HASH")).thenReturn(true);

        authService.login(login(EMAIL, "Dung@12345"));

        assertThat(user.getPasswordHash()).isEqualTo("$2a$12$NEW");
    }

    // ───────────────────────── Đăng ký / xác thực email ─────────────────────────

    @Test
    void dangKy_emailDaTonTai_409() {
        when(nguoiDungRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertStatus(() -> authService.register(register(" KHACH@example.com ")), HttpStatus.CONFLICT);
    }

    @Test
    void dangKy_haiRequestSongSong_uniqueIndexChan_409() {
        when(vaiTroRepository.findByCode("GUEST")).thenReturn(Optional.of(VaiTro.builder().code("GUEST").build()));
        when(nguoiDungRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_email"));

        assertStatus(() -> authService.register(register("moi@example.com")), HttpStatus.CONFLICT);
    }

    @Test
    void dangKy_hopLe_choXacThuc_chiLuuHashCuaTokenTrongLinkEmail() {
        when(vaiTroRepository.findByCode("GUEST")).thenReturn(Optional.of(VaiTro.builder().code("GUEST").build()));
        when(nguoiDungRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        authService.register(register(" Moi@Example.com "));

        ArgumentCaptor<NguoiDung> saved = ArgumentCaptor.forClass(NguoiDung.class);
        verify(nguoiDungRepository).saveAndFlush(saved.capture());
        NguoiDung u = saved.getValue();
        assertThat(u.getEmail()).isEqualTo("moi@example.com");
        assertThat(u.getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(u.getPasswordHash()).isEqualTo("$2a$12$NEW");
        assertThat(u.getVerificationExpiresAt()).isEqualTo(NOW.plusHours(24));
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(eq("moi@example.com"), contains("Xác thực"), body.capture());
        Matcher m = Pattern.compile("token=([^\\s&]+)").matcher(body.getValue());
        assertThat(m.find()).isTrue();
        String rawToken = java.net.URLDecoder.decode(m.group(1), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(u.getVerificationToken()).isNotEqualTo(rawToken).isEqualTo(CryptoService.sha256Hex(rawToken));
    }

    @Test
    @SuppressWarnings("unchecked")
    void xacThucEmail_linkHetHan_410() {
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setVerificationExpiresAt(NOW.minusMinutes(1));
        when(nguoiDungRepository.findOne(any(Specification.class))).thenReturn(Optional.of(user));

        assertStatus(() -> authService.verifyEmail("token"), HttpStatus.GONE);
        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    }

    @Test
    @SuppressWarnings("unchecked")
    void xacThucEmail_hopLe_kichHoatVaLinkChiDung1Lan() {
        user.setStatus(UserStatus.PENDING_VERIFICATION);
        user.setVerificationExpiresAt(NOW.plusHours(1));
        when(nguoiDungRepository.findOne(any(Specification.class))).thenReturn(Optional.of(user));

        authService.verifyEmail(" token ");

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getEmailVerifiedAt()).isEqualTo(NOW);
        assertThat(user.getVerificationToken()).isNull();
    }

    @Test
    void xacThucEmail_tokenRong_400() {
        assertStatus(() -> authService.verifyEmail("  "), HttpStatus.BAD_REQUEST);
    }

    // ───────────────────────── Refresh / Logout ─────────────────────────

    @Test
    void refresh_taiKhoanDaBiKhoaSauKhiDangNhap_thuHoiMoiPhienVa401() {
        user.setStatus(UserStatus.LOCKED);
        when(refreshTokenService.rotate("old")).thenReturn(new RefreshTokenService.RotationResult(user, "new"));

        assertStatus(() -> authService.refresh("old"), HttpStatus.UNAUTHORIZED);
        verify(refreshTokenService).revokeAllForUser("u-1");
    }

    @Test
    void logout_duaAccessTokenVaoBlacklistVaThuHoiRefreshToken() {
        when(jwtTokenProvider.validateAccessToken("access-jwt")).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromJWT("access-jwt")).thenReturn("u-1");

        authService.logout("access-jwt", "refresh-raw");

        verify(tokenBlacklistService).add(eq("access-jwt"), any());
        verify(refreshTokenService).revoke("refresh-raw");
    }

    private static LoginRequest login(String email, String password) {
        LoginRequest r = new LoginRequest();
        r.setEmail(email);
        r.setPassword(password);
        return r;
    }

    private static RegisterRequest register(String email) {
        RegisterRequest r = new RegisterRequest();
        r.setEmail(email);
        r.setFullName(" Khách Mới ");
        r.setPassword("Dung@12345");
        return r;
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
