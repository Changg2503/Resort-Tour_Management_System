package com.dev.backend.devA;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.ChangePasswordRequest;
import com.dev.backend.dto.request.UpdateNguoiDungRequest;
import com.dev.backend.dto.response.NguoiDungResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.NguoiDungMapper;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.MustChangePasswordInterceptor;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.service.entities.NguoiDungService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Unit test nhanh của Dev A: 2 lỗi IDOR + MustChangePasswordInterceptor. */
class NguoiDungIdorDevATest {

    private NguoiDungRepository repo;
    private NguoiDungMapper mapper;
    private AuditLogService audit;
    private RefreshTokenService refresh;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private NguoiDungService service;

    @BeforeEach
    void setUp() {
        repo = mock(NguoiDungRepository.class);
        mapper = mock(NguoiDungMapper.class);
        audit = mock(AuditLogService.class);
        refresh = mock(RefreshTokenService.class);
        service = new NguoiDungService(repo, mapper, encoder, audit, refresh);
        when(mapper.toResponse(any())).thenAnswer(i -> {
            NguoiDung u = i.getArgument(0);
            return NguoiDungResponse.builder().id(u.getId()).fullName(u.getFullName()).phone(u.getPhone())
                    .mustChangePassword(u.getMustChangePassword()).build();
        });
        when(repo.save(any(NguoiDung.class))).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void loginAs(String id, String role, boolean mustChange) {
        CustomUserDetails cud = new CustomUserDetails(id, id + "@x.vn", "h", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), mustChange);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    private NguoiDung stubUser(String id, String rawPassword) {
        NguoiDung u = NguoiDung.builder().email(id + "@x.vn").fullName("U").passwordHash(encoder.encode(rawPassword))
                .status(UserStatus.ACTIVE).mustChangePassword(true).build();
        u.setId(id);
        when(repo.findById(id)).thenReturn(Optional.of(u));
        when(repo.findForUpdateByEmail(id + "@x.vn")).thenReturn(Optional.of(u));   // change-password khóa dòng
        return u;
    }

    // ---------------------------------------------------- GET /api/user/user/{id}

    @Test
    void userDetail_nguoiKhac_403_khongTraCuuDb() {
        loginAs("u1", "GUEST", false);
        assertThatThrownBy(() -> service.userDetail("u2"))
                .isInstanceOf(CommonException.class)
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(repo, never()).findById(any());
    }

    @Test
    void userDetail_chinhChu_hoacManager_ok() {
        stubUser("u2", "Abcdef12");
        loginAs("u2", "GUEST", false);
        assertThat(service.userDetail("u2").getId()).isEqualTo("u2");
        loginAs("m1", "MANAGER", false);
        assertThat(service.userDetail("u2").getId()).isEqualTo("u2");
    }

    @Test
    void userDetail_adminIdKhongTonTai_404() {
        loginAs("a1", "ADMIN", false);
        when(repo.findById("nope")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.userDetail("nope"))
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    // ---------------------------------------------------------- PUT /me, đổi MK

    @Test
    void updateMe_capNhatChinhMinhTheoSecurityContext() {
        NguoiDung me = stubUser("u1", "Abcdef12");
        loginAs("u1", "GUEST", false);
        service.updateMe(UpdateNguoiDungRequest.builder().fullName("  Tên Mới ").phone(" ").build());
        assertThat(me.getFullName()).isEqualTo("Tên Mới");
        assertThat(me.getPhone()).isNull();
        verify(audit).log(AuditAction.PROFILE_UPDATE, "NGUOI_DUNG", "u1", "fields=fullName");
    }

    @Test
    void changePassword_saiMatKhauHienTai_400() {
        stubUser("u1", "Abcdef12");
        loginAs("u1", "RECEPTIONIST", true);
        assertThatThrownBy(() -> service.changeMyPassword(new ChangePasswordRequest("Sai12345", "NewPass123")))
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(refresh, never()).revokeAllForUser(any());
    }

    @Test
    void changePassword_trungMatKhauCu_400() {
        stubUser("u1", "Abcdef12");
        loginAs("u1", "RECEPTIONIST", true);
        assertThatThrownBy(() -> service.changeMyPassword(new ChangePasswordRequest("Abcdef12", "Abcdef12")))
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void changePassword_thanhCong_boCoMustChange_revoke_audit() {
        NguoiDung me = stubUser("u1", "Abcdef12");
        loginAs("u1", "RECEPTIONIST", true);
        service.changeMyPassword(new ChangePasswordRequest("Abcdef12", "NewPass123"));
        assertThat(encoder.matches("NewPass123", me.getPasswordHash())).isTrue();
        assertThat(me.getMustChangePassword()).isFalse();
        verify(refresh).revokeAllForUser("u1");
        verify(audit).log(AuditAction.PASSWORD_CHANGED, "NGUOI_DUNG", "u1", "self");
    }

    @Test
    void changePassword_W1m6_sai5Lan_khoaTam423_dungMatKhauCungBiChan_audit() {
        NguoiDung me = stubUser("u1", "Abcdef12");
        loginAs("u1", "GUEST", false);
        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.changeMyPassword(new ChangePasswordRequest("Sai12345", "NewPass123")))
                    .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
        assertThat(me.getFailedLoginCount()).isEqualTo(4);
        assertThatThrownBy(() -> service.changeMyPassword(new ChangePasswordRequest("Sai12345", "NewPass123")))
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.LOCKED));
        assertThat(me.getLockedUntil()).isAfter(java.time.LocalDateTime.now().plusMinutes(14));
        verify(audit).log(eq(AuditAction.ACCOUNT_TEMP_LOCKED), eq("NGUOI_DUNG"), eq("u1"), anyString());
        // đang khóa: kể cả đúng mật khẩu cũng 423, không đổi
        assertThatThrownBy(() -> service.changeMyPassword(new ChangePasswordRequest("Abcdef12", "NewPass123")))
                .satisfies(t -> assertThat(((CommonException) t).getHttpStatus()).isEqualTo(HttpStatus.LOCKED));
        assertThat(encoder.matches("Abcdef12", me.getPasswordHash())).isTrue();
        verify(refresh, never()).revokeAllForUser(any());
    }

    @Test
    void changePassword_thanhCong_resetBoDemSai() {
        NguoiDung me = stubUser("u1", "Abcdef12");
        me.setFailedLoginCount(3);
        loginAs("u1", "GUEST", false);
        service.changeMyPassword(new ChangePasswordRequest("Abcdef12", "NewPass123"));
        assertThat(me.getFailedLoginCount()).isZero();
        assertThat(me.getLockedUntil()).isNull();
    }

    // -------------------------------------------------- MustChangePasswordInterceptor

    private static boolean pass(String method, String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        return new MustChangePasswordInterceptor().preHandle(req, new MockHttpServletResponse(), new Object());
    }

    @Test
    void interceptor_mustChange_chanApiKhac_403() {
        loginAs("u1", "RECEPTIONIST", true);
        assertThatThrownBy(() -> pass("GET", "/api/phong/1"))
                .isInstanceOf(CommonException.class)
                .satisfies(t -> {
                    CommonException ex = (CommonException) t;
                    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getData()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
                });
        assertThatThrownBy(() -> pass("PUT", "/api/user/me")).isInstanceOf(CommonException.class);
    }

    @Test
    void interceptor_mustChange_choPhepNgoaiLe() {
        loginAs("u1", "RECEPTIONIST", true);
        assertThat(pass("GET", "/api/user/me")).isTrue();
        assertThat(pass("POST", "/api/user/me/change-password")).isTrue();
        assertThat(pass("POST", "/api/auth/logout")).isTrue();
    }

    @Test
    void interceptor_khongPhaiDoiMatKhau_hoacChuaDangNhap_choQua() {
        loginAs("u1", "RECEPTIONIST", false);
        assertThat(pass("GET", "/api/phong/1")).isTrue();
        SecurityContextHolder.clearContext();
        assertThat(pass("GET", "/api/hang-phong/1")).isTrue();
    }
}
