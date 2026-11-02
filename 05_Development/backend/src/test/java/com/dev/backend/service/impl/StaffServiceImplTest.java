package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.request.StaffRoleChangeRequest;
import com.dev.backend.dto.request.StaffStatusChangeRequest;
import com.dev.backend.dto.response.StaffResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.VaiTroRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.validation.StrongPasswordValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.SecureRandom;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC03 Quản lý tài khoản &amp; phân quyền nhân viên — Module 1
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-01, BR-BIZ-02 (mở khóa), BR-BIZ-05 (1 vai trò), BR-BIZ-06 (≥ 2 ADMIN, không tự đổi), BR03-3 (MANAGER bị giới hạn), BR-LEGAL-05
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StaffServiceImplTest {

    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private VaiTroRepository vaiTroRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditLogService auditLogService;
    @Mock private EmailService emailService;
    @Mock private RefreshTokenService refreshTokenService;

    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StaffServiceImpl(nguoiDungRepository, vaiTroRepository, passwordEncoder, auditLogService,
                emailService, refreshTokenService, "http://localhost:5173");
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$HASH");
        for (String code : StaffServiceImpl.STAFF_ROLES) {
            when(vaiTroRepository.findByCode(code)).thenReturn(Optional.of(VaiTro.builder().code(code).name(code).build()));
        }
        when(nguoiDungRepository.saveAndFlush(any())).thenAnswer(inv -> {
            NguoiDung u = inv.getArgument(0);
            u.setId("new-id");
            return u;
        });
        when(nguoiDungRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void taoNhanVien_emailChuanHoa_matKhauTamManh_batDoiMatKhau_guiEmail() {
        loginAs("admin-1", "ADMIN");

        StaffResponse res = service.create(create(" LeTan@Resort.vn ", "receptionist"));

        ArgumentCaptor<NguoiDung> saved = ArgumentCaptor.forClass(NguoiDung.class);
        verify(nguoiDungRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("letan@resort.vn");
        assertThat(saved.getValue().getMustChangePassword()).isTrue();
        assertThat(saved.getValue().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.getValue().getRoles()).extracting(VaiTro::getCode).containsExactly("RECEPTIONIST");
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(eq("letan@resort.vn"), anyString(), body.capture());
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Mật khẩu tạm: (\\S+)").matcher(body.getValue());
        assertThat(m.find()).isTrue();
        assertThat(StrongPasswordValidator.isStrong(m.group(1))).isTrue();
        verify(passwordEncoder).encode(m.group(1));
        assertThat(res.getTemporaryPassword()).as("Môi trường thật không trả mật khẩu tạm trong response").isNull();
        assertThat(res.getEmailDelivered()).isTrue();
        verify(auditLogService).log(eq(AuditAction.STAFF_CREATE), anyString(), eq("new-id"), eq("role=RECEPTIONIST"));
    }

    @Test
    void taoNhanVien_emailTrung_409() {
        loginAs("admin-1", "ADMIN");
        when(nguoiDungRepository.existsByEmail("letan@resort.vn")).thenReturn(true);

        assertStatus(() -> service.create(create("letan@resort.vn", "RECEPTIONIST")), HttpStatus.CONFLICT);
    }

    @Test
    void taoNhanVien_vaiTroKhongHopLe_400() {
        loginAs("admin-1", "ADMIN");

        assertStatus(() -> service.create(create("a@resort.vn", "GUEST")), HttpStatus.BAD_REQUEST);
    }

    @Test
    void quanLy_khongDuocTaoTaiKhoanManagerHoacAdmin_403() {
        loginAs("mgr-1", "MANAGER");

        assertStatus(() -> service.create(create("a@resort.vn", "ADMIN")), HttpStatus.FORBIDDEN);
        assertStatus(() -> service.create(create("b@resort.vn", "MANAGER")), HttpStatus.FORBIDDEN);
    }

    @Test
    void doiVaiTro_tuDoiChinhMinh_400() {
        loginAs("admin-1", "ADMIN");
        account("admin-1", "ADMIN", UserStatus.ACTIVE);

        assertStatus(() -> service.changeRole("admin-1", roleReq("MANAGER")), HttpStatus.BAD_REQUEST);
    }

    @Test
    void haQuyenAdmin_khiChiConDung2AdminHoatDong_409() {
        loginAs("admin-1", "ADMIN");
        account("admin-2", "ADMIN", UserStatus.ACTIVE);
        when(nguoiDungRepository.lockActiveAdmins()).thenReturn(List.of(new NguoiDung(), new NguoiDung()));

        assertStatus(() -> service.changeRole("admin-2", roleReq("MANAGER")), HttpStatus.CONFLICT);
    }

    @Test
    void haQuyenAdmin_khiCon3Admin_thayToanBoVaiTroBang1VaiTro() {
        loginAs("admin-1", "ADMIN");
        NguoiDung target = account("admin-2", "ADMIN", UserStatus.ACTIVE);
        target.getRoles().add(VaiTro.builder().code("RECEPTIONIST").build());   // dữ liệu cũ nhiều vai trò
        when(nguoiDungRepository.lockActiveAdmins()).thenReturn(List.of(new NguoiDung(), new NguoiDung(), new NguoiDung()));

        StaffResponse res = service.changeRole("admin-2", roleReq("MANAGER"));

        assertThat(target.getRoles()).extracting(VaiTro::getCode).containsExactly("MANAGER");
        assertThat(res.getRole()).isEqualTo("MANAGER");
    }

    @Test
    void quanLy_khongDuocThaoTacTrenTaiKhoanAdmin_403() {
        loginAs("mgr-1", "MANAGER");
        account("admin-2", "ADMIN", UserStatus.ACTIVE);

        assertStatus(() -> service.changeStatus("admin-2", statusReq(UserStatus.DISABLED)), HttpStatus.FORBIDDEN);
    }

    @Test
    void voHieuHoa_catPhienNgay() {
        loginAs("admin-1", "ADMIN");
        NguoiDung u = account("u-2", "RECEPTIONIST", UserStatus.ACTIVE);

        service.changeStatus("u-2", statusReq(UserStatus.DISABLED));

        assertThat(u.getStatus()).isEqualTo(UserStatus.DISABLED);
        verify(refreshTokenService).revokeAllForUser("u-2");
    }

    @Test
    void moKhoa_xoaBoDemDangNhapSai() {
        loginAs("admin-1", "ADMIN");
        NguoiDung u = account("u-2", "RECEPTIONIST", UserStatus.LOCKED);
        u.setFailedLoginCount(10);

        service.changeStatus("u-2", statusReq(UserStatus.ACTIVE));

        assertThat(u.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(u.getFailedLoginCount()).isZero();
        verify(refreshTokenService, never()).revokeAllForUser(anyString());
    }

    @Test
    void doiTrangThai_chiNhanActiveHoacDisabled() {
        loginAs("admin-1", "ADMIN");
        account("u-2", "RECEPTIONIST", UserStatus.ACTIVE);

        assertStatus(() -> service.changeStatus("u-2", statusReq(UserStatus.LOCKED)), HttpStatus.BAD_REQUEST);
    }

    @Test
    void taiKhoanDaAnDanhHoa_khongDoiTrangThai_409() {
        loginAs("admin-1", "ADMIN");
        account("u-2", "GUEST", UserStatus.ANONYMIZED);

        assertStatus(() -> service.changeStatus("u-2", statusReq(UserStatus.ACTIVE)), HttpStatus.CONFLICT);
    }

    @Test
    void datLaiMatKhau_capMatKhauTamMoiVaThuHoiPhien() {
        loginAs("admin-1", "ADMIN");
        NguoiDung u = account("u-2", "FNB_STAFF", UserStatus.ACTIVE);

        when(emailService.isDevMode()).thenReturn(true);   // chế độ dev: response kèm mật khẩu tạm để demo
        StaffResponse res = service.resetPassword("u-2");

        assertThat(u.getMustChangePassword()).isTrue();
        assertThat(res.getTemporaryPassword()).hasSize(12);
        verify(refreshTokenService).revokeAllForUser("u-2");
    }

    @Test
    void guiEmailThatBai_vanTaoTaiKhoan_baoEmailDeliveredFalse() {
        loginAs("admin-1", "ADMIN");
        org.mockito.Mockito.doThrow(new RuntimeException("SMTP lỗi")).when(emailService).send(anyString(), anyString(), anyString());

        StaffResponse res = service.create(create("b@resort.vn", "TOUR_GUIDE"));

        assertThat(res.getId()).isEqualTo("new-id");
        assertThat(res.getEmailDelivered()).isFalse();
    }

    @Test
    void khachHang_khongPhaiNhanVien_404KhiDatLaiMatKhau() {
        loginAs("admin-1", "ADMIN");
        account("g-1", "GUEST", UserStatus.ACTIVE);

        assertStatus(() -> service.resetPassword("g-1"), HttpStatus.NOT_FOUND);
    }

    @Test
    void matKhauTam_luonManhVaKhongCoKyTuDeNhamLan() {
        SecureRandom rnd = new SecureRandom();
        for (int i = 0; i < 200; i++) {
            String p = StaffServiceImpl.generateTemporaryPassword(rnd);
            assertThat(p).hasSize(12).doesNotContain("0", "1", "O", "I", "l");
            assertThat(StrongPasswordValidator.isStrong(p)).isTrue();
        }
    }

    private NguoiDung account(String id, String role, UserStatus status) {
        NguoiDung u = NguoiDung.builder().email(id + "@resort.vn").fullName("NV " + id).status(status).failedLoginCount(0)
                .mustChangePassword(false).roles(new HashSet<>(Set.of(VaiTro.builder().code(role).build()))).build();
        u.setId(id);
        when(nguoiDungRepository.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    private static StaffCreateRequest create(String email, String role) {
        StaffCreateRequest r = new StaffCreateRequest();
        r.setEmail(email);
        r.setFullName(" Nhân Viên Mới ");
        r.setRoleCode(role);
        return r;
    }

    private static StaffRoleChangeRequest roleReq(String role) {
        StaffRoleChangeRequest r = new StaffRoleChangeRequest();
        r.setRoleCode(role);
        return r;
    }

    private static StaffStatusChangeRequest statusReq(UserStatus s) {
        StaffStatusChangeRequest r = new StaffStatusChangeRequest();
        r.setStatus(s);
        return r;
    }

    private static void loginAs(String id, String role) {
        CustomUserDetails user = new CustomUserDetails(id, id + "@resort.vn", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
