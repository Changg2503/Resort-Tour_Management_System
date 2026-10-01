package com.dev.backend.devA;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.request.StaffRoleChangeRequest;
import com.dev.backend.dto.request.StaffStatusChangeRequest;
import com.dev.backend.dto.request.StaffUpdateRequest;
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
import com.dev.backend.service.impl.StaffServiceImpl;
import com.dev.backend.validation.StrongPasswordValidator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit test nhanh của Dev A cho UC03 (StaffServiceImpl) — Mockito, không cần DB. */
class StaffServiceDevATest {

    private NguoiDungRepository nguoiDungRepository;
    private VaiTroRepository vaiTroRepository;
    private AuditLogService auditLogService;
    private EmailService emailService;
    private RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        nguoiDungRepository = mock(NguoiDungRepository.class);
        vaiTroRepository = mock(VaiTroRepository.class);
        auditLogService = mock(AuditLogService.class);
        emailService = mock(EmailService.class);
        refreshTokenService = mock(RefreshTokenService.class);
        service = new StaffServiceImpl(nguoiDungRepository, vaiTroRepository, passwordEncoder,
                auditLogService, emailService, refreshTokenService, "http://localhost:5173");
        for (String code : List.of("GUEST", "RECEPTIONIST", "FNB_STAFF", "TOUR_GUIDE", "MANAGER", "ADMIN")) {
            when(vaiTroRepository.findByCode(code)).thenReturn(Optional.of(role(code)));
        }
        when(nguoiDungRepository.save(any(NguoiDung.class))).thenAnswer(i -> i.getArgument(0));
        when(nguoiDungRepository.saveAndFlush(any(NguoiDung.class))).thenAnswer(i -> {
            NguoiDung u = i.getArgument(0);
            u.setId("new-id");
            return u;
        });
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------- helpers

    private static VaiTro role(String code) {
        VaiTro v = VaiTro.builder().code(code).name(code).build();
        v.setId("role-" + code);
        return v;
    }

    private static NguoiDung user(String id, String roleCode, UserStatus status) {
        NguoiDung u = NguoiDung.builder().email(id + "@x.vn").fullName("User " + id).passwordHash("h")
                .status(status).roles(new HashSet<>(Set.of(role(roleCode)))).build();
        u.setId(id);
        return u;
    }

    private void loginAs(String id, String roleCode) {
        CustomUserDetails cud = new CustomUserDetails(id, id + "@x.vn", "h", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + roleCode)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    private void stubFind(NguoiDung u) {
        when(nguoiDungRepository.findById(u.getId())).thenReturn(Optional.of(u));
    }

    /** BR-BIZ-06: số ADMIN ACTIVE lấy qua lockActiveAdmins() (PESSIMISTIC_WRITE). */
    private void stubActiveAdmins(long n) {
        List<NguoiDung> admins = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) admins.add(user("adm-" + i, "ADMIN", UserStatus.ACTIVE));
        when(nguoiDungRepository.lockActiveAdmins()).thenReturn(admins);
    }

    private static HttpStatus statusOf(Throwable t) {
        return ((CommonException) t).getHttpStatus();
    }

    // ------------------------------------------------------------------ create

    @Test
    void create_adminTaoLeTan_matKhauTamBcrypt_mustChange_1VaiTro_audit_email() {
        loginAs("admin-1", "ADMIN");
        when(emailService.isDevMode()).thenReturn(true);

        StaffResponse res = service.create(StaffCreateRequest.builder()
                .fullName("  Nguyễn Văn A ").email("  LeTan@Resort.VN ").phone("").roleCode("receptionist").build());

        ArgumentCaptor<NguoiDung> cap = ArgumentCaptor.forClass(NguoiDung.class);
        verify(nguoiDungRepository).saveAndFlush(cap.capture());
        NguoiDung saved = cap.getValue();
        assertThat(saved.getEmail()).isEqualTo("letan@resort.vn");           // BR-DATA-07 chuẩn hóa
        assertThat(saved.getFullName()).isEqualTo("Nguyễn Văn A");
        assertThat(saved.getPhone()).isNull();
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.getMustChangePassword()).isTrue();
        assertThat(saved.getEmailVerifiedAt()).isNotNull();
        assertThat(saved.getRoles()).extracting(VaiTro::getCode).containsExactly("RECEPTIONIST"); // BR-BIZ-05

        String temp = res.getTemporaryPassword();
        assertThat(temp).hasSize(12);
        assertThat(StrongPasswordValidator.isStrong(temp)).isTrue();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo(temp); // BR-BIZ-01
        assertThat(passwordEncoder.matches(temp, saved.getPasswordHash())).isTrue();

        verify(auditLogService).log(eq(AuditAction.STAFF_CREATE), eq("NGUOI_DUNG"), eq("new-id"), eq("role=RECEPTIONIST"));
        verify(emailService).send(eq("letan@resort.vn"), anyString(), contains(temp));
        assertThat(res.getRole()).isEqualTo("RECEPTIONIST");
    }

    @Test
    void create_W1m7_loiGuiEmail_khongNemLoi_emailDeliveredFalse() {
        loginAs("admin-1", "ADMIN");
        when(emailService.isDevMode()).thenReturn(false);
        doThrow(new RuntimeException("smtp down")).when(emailService).send(anyString(), anyString(), anyString());

        StaffResponse res = service.create(StaffCreateRequest.builder()
                .fullName("B").email("b@x.vn").roleCode("RECEPTIONIST").build());
        assertThat(res.getId()).isEqualTo("new-id");                      // tài khoản vẫn được tạo
        assertThat(res.getEmailDelivered()).isFalse();

        NguoiDung u = user("staff-1", "RECEPTIONIST", UserStatus.ACTIVE);
        stubFind(u);
        assertThat(service.resetPassword("staff-1").getEmailDelivered()).isFalse();
    }

    @Test
    void create_khongDevMode_khongTraMatKhauTam() {
        loginAs("admin-1", "ADMIN");
        when(emailService.isDevMode()).thenReturn(false);
        StaffResponse res = service.create(StaffCreateRequest.builder()
                .fullName("B").email("b@x.vn").roleCode("FNB_STAFF").build());
        assertThat(res.getTemporaryPassword()).isNull();
        assertThat(res.getEmailDelivered()).isTrue();
    }

    @Test
    void create_matKhauTamNgauNhien_moiLanKhacNhau() {
        loginAs("admin-1", "ADMIN");
        when(emailService.isDevMode()).thenReturn(true);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String p = service.create(StaffCreateRequest.builder()
                    .fullName("B").email("b" + i + "@x.vn").roleCode("TOUR_GUIDE").build()).getTemporaryPassword();
            assertThat(StrongPasswordValidator.isStrong(p)).isTrue();
            seen.add(p);
        }
        assertThat(seen).hasSize(20);
    }

    @Test
    void create_emailTrung_409() {
        loginAs("admin-1", "ADMIN");
        when(nguoiDungRepository.existsByEmail("dup@x.vn")).thenReturn(true);
        assertThatThrownBy(() -> service.create(StaffCreateRequest.builder()
                .fullName("B").email("DUP@x.vn").roleCode("RECEPTIONIST").build()))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
        verify(nguoiDungRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_roleGuestHoacKhongTonTai_400() {
        loginAs("admin-1", "ADMIN");
        for (String r : List.of("GUEST", "XYZ", "")) {
            assertThatThrownBy(() -> service.create(StaffCreateRequest.builder()
                    .fullName("B").email("b@x.vn").roleCode(r).build()))
                    .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST));
        }
    }

    @Test
    void create_managerTaoAdminHoacManager_403() {
        loginAs("mgr-1", "MANAGER");
        for (String r : List.of("ADMIN", "MANAGER")) {
            assertThatThrownBy(() -> service.create(StaffCreateRequest.builder()
                    .fullName("B").email("b@x.vn").roleCode(r).build()))
                    .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.FORBIDDEN));
        }
        // MANAGER tạo RECEPTIONIST được
        assertThat(service.create(StaffCreateRequest.builder()
                .fullName("B").email("b@x.vn").roleCode("RECEPTIONIST").build()).getRole()).isEqualTo("RECEPTIONIST");
    }

    // --------------------------------------------------------------- get/update

    @Test
    void get_idCuaKhachGuest_404() {
        loginAs("admin-1", "ADMIN");
        stubFind(user("guest-1", "GUEST", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.get("guest-1"))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void update_managerSuaAdmin_403_nhungSuaChinhMinhDuoc() {
        loginAs("mgr-1", "MANAGER");
        stubFind(user("admin-2", "ADMIN", UserStatus.ACTIVE));
        stubFind(user("mgr-1", "MANAGER", UserStatus.ACTIVE));
        StaffUpdateRequest req = StaffUpdateRequest.builder().fullName("Tên mới").phone("0912345678").build();

        assertThatThrownBy(() -> service.update("admin-2", req))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(service.update("mgr-1", req).getFullName()).isEqualTo("Tên mới");
        verify(auditLogService).log(AuditAction.STAFF_UPDATE, "NGUOI_DUNG", "mgr-1", "fields=fullName,phone");
    }

    // -------------------------------------------------------------------- role

    @Test
    void changeRole_thayToanBoBangDung1VaiTro_audit() {
        loginAs("admin-1", "ADMIN");
        NguoiDung u = user("staff-1", "RECEPTIONIST", UserStatus.ACTIVE);
        u.getRoles().add(role("GUEST"));                                  // dữ liệu cũ nhiều vai trò
        stubFind(u);

        StaffResponse res = service.changeRole("staff-1", new StaffRoleChangeRequest("TOUR_GUIDE"));

        assertThat(u.getRoles()).extracting(VaiTro::getCode).containsExactly("TOUR_GUIDE"); // BR-BIZ-05
        assertThat(res.getRole()).isEqualTo("TOUR_GUIDE");
        verify(auditLogService).log(AuditAction.STAFF_ROLE_CHANGE, "NGUOI_DUNG", "staff-1", "from=RECEPTIONIST,to=TOUR_GUIDE");
    }

    @Test
    void changeRole_chinhMinh_400() {
        loginAs("admin-1", "ADMIN");
        stubFind(user("admin-1", "ADMIN", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.changeRole("admin-1", new StaffRoleChangeRequest("MANAGER")))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void changeRole_haAdminKhiChiCon2AdminActive_409() {
        loginAs("admin-1", "ADMIN");
        stubFind(user("admin-2", "ADMIN", UserStatus.ACTIVE));
        stubActiveAdmins(2);
        assertThatThrownBy(() -> service.changeRole("admin-2", new StaffRoleChangeRequest("MANAGER")))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
        verify(nguoiDungRepository).lockActiveAdmins();                  // khóa FOR UPDATE, không dùng count()
    }

    @Test
    void changeRole_managerGanManager_403() {
        loginAs("mgr-1", "MANAGER");
        stubFind(user("staff-1", "RECEPTIONIST", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.changeRole("staff-1", new StaffRoleChangeRequest("MANAGER")))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    // ------------------------------------------------------------------ status

    @Test
    void changeStatus_tuVoHieuHoaChinhMinh_400() {
        loginAs("admin-1", "ADMIN");
        stubFind(user("admin-1", "ADMIN", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.changeStatus("admin-1", new StaffStatusChangeRequest(UserStatus.DISABLED)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void changeStatus_voHieuHoaAdmin_con2_409_con3_ok_revoke() {
        loginAs("admin-1", "ADMIN");
        NguoiDung a2 = user("admin-2", "ADMIN", UserStatus.ACTIVE);
        stubFind(a2);

        stubActiveAdmins(2);
        assertThatThrownBy(() -> service.changeStatus("admin-2", new StaffStatusChangeRequest(UserStatus.DISABLED)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
        verify(refreshTokenService, never()).revokeAllForUser(any());

        stubActiveAdmins(3);
        StaffResponse res = service.changeStatus("admin-2", new StaffStatusChangeRequest(UserStatus.DISABLED));
        assertThat(res.getStatus()).isEqualTo(UserStatus.DISABLED);
        verify(refreshTokenService).revokeAllForUser("admin-2");
        verify(auditLogService).log(AuditAction.STAFF_STATUS_CHANGE, "NGUOI_DUNG", "admin-2", "from=ACTIVE,to=DISABLED");
    }

    @Test
    void changeStatus_moKhoaLocked_resetBoDem() {
        loginAs("admin-1", "ADMIN");
        NguoiDung u = user("staff-1", "FNB_STAFF", UserStatus.LOCKED);
        u.setFailedLoginCount(10);
        u.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        stubFind(u);

        service.changeStatus("staff-1", new StaffStatusChangeRequest(UserStatus.ACTIVE));
        assertThat(u.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(u.getFailedLoginCount()).isZero();
        assertThat(u.getLockedUntil()).isNull();
    }

    @Test
    void changeStatus_giaTriLocked_400() {
        loginAs("admin-1", "ADMIN");
        stubFind(user("staff-1", "FNB_STAFF", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.changeStatus("staff-1", new StaffStatusChangeRequest(UserStatus.LOCKED)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    // ----------------------------------------------------------- reset password

    @Test
    void resetPassword_matKhauTamMoi_mustChange_revoke_audit() {
        loginAs("admin-1", "ADMIN");
        when(emailService.isDevMode()).thenReturn(true);
        NguoiDung u = user("staff-1", "RECEPTIONIST", UserStatus.ACTIVE);
        stubFind(u);

        StaffResponse res = service.resetPassword("staff-1");
        assertThat(passwordEncoder.matches(res.getTemporaryPassword(), u.getPasswordHash())).isTrue();
        assertThat(u.getMustChangePassword()).isTrue();
        verify(refreshTokenService).revokeAllForUser("staff-1");
        verify(auditLogService).log(eq(AuditAction.STAFF_PASSWORD_RESET), eq("NGUOI_DUNG"), eq("staff-1"), any());
        verify(emailService).send(eq("staff-1@x.vn"), anyString(), contains(res.getTemporaryPassword()));
    }

    @Test
    void resetPassword_managerResetManagerKhac_403() {
        loginAs("mgr-1", "MANAGER");
        stubFind(user("mgr-2", "MANAGER", UserStatus.ACTIVE));
        assertThatThrownBy(() -> service.resetPassword("mgr-2"))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.FORBIDDEN));
    }
}
