package com.dev.backend.contract.uc03;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.validation.StrongPasswordValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.dev.backend.support.TestUsers.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev A: UC03 Quản lý tài khoản & phân quyền Staff (TEAM_CONTRACT mục 4.2).
 * <p>
 * Phụ thuộc (qua HTTP, không tham chiếu tên lớp): controller/AdminStaffController (/api/admin/staff, /api/admin/roles),
 * service/StaffService + impl, dto StaffCreateRequest{fullName,email,phone,roleCode}, StaffRoleChangeRequest{roleCode},
 * StaffStatusChangeRequest{status}, StaffResponse{id,email,fullName,phone,status,role,...,temporaryPassword?},
 * RefreshTokenService.revokeAllForUser (Dev C), EmailService.send/isDevMode, AuditAction.STAFF_*.
 * <p>
 * Mô phỏng CSDL: derived query + Specification (Criteria API) được thông dịch trong bộ nhớ; nếu dev dùng @Query JPQL,
 * cần đăng ký handler: db.handle(NguoiDungRepository.class, "tênMethod", args -> ...) (xem cảnh báo [InMemoryRepo] ở stderr).
 * Trạng thái: chờ merge code Dev A. Chạy: runtests.sh &lt;backend&gt; contract.uc03
 */
@Tag("contract")
class AdminStaffContractTest extends AbstractApiTest {

    NguoiDung admin1;
    NguoiDung admin2;
    NguoiDung manager;
    NguoiDung receptionist;
    NguoiDung guest;

    @BeforeEach
    void seed() {
        admin1 = saveUser("admin1@test.local", "ADMIN");
        admin2 = saveUser("admin2@test.local", "ADMIN");
        manager = saveUser("manager@test.local", "MANAGER");
        receptionist = saveUser("rec@test.local", "RECEPTIONIST");
        guest = saveUser("guest@test.local", "GUEST");
    }

    private ResultActions create(NguoiDung actor, String email, String roleCode) throws Exception {
        return mvc.perform(post("/api/admin/staff").with(as(actor)).contentType(MediaType.APPLICATION_JSON)
                .content(json("fullName", "Nhân Viên Mới", "email", email, "phone", "0911222333", "roleCode", roleCode)));
    }

    private ResultActions changeRole(NguoiDung actor, NguoiDung target, String roleCode) throws Exception {
        return mvc.perform(patch("/api/admin/staff/{id}/role", target.getId()).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json("roleCode", roleCode)));
    }

    private ResultActions changeStatus(NguoiDung actor, NguoiDung target, String status) throws Exception {
        return mvc.perform(patch("/api/admin/staff/{id}/status", target.getId()).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json("status", status)));
    }

    private static Set<String> roleCodes(NguoiDung u) {
        Set<String> s = new HashSet<>();
        u.getRoles().forEach(r -> s.add(r.getCode()));
        return s;
    }

    private RefreshToken tokenFor(NguoiDung u) {
        return db.save(RefreshToken.builder().nguoiDung(u).tokenHash("h-" + u.getId()).expiresAt(LocalDateTime.now().plusDays(7)).build());
    }

    // ================================================================== TC-UC03-04 RBAC

    @Test
    @DisplayName("TC-UC03-04 | BR-LEGAL-06 | GUEST/RECEPTIONIST/FNB_STAFF/TOUR_GUIDE gọi GET /api/admin/staff -> 403")
    void nonAdminCannotListStaff() throws Exception {
        NguoiDung fnb = saveUser("fnb@test.local", "FNB_STAFF");
        NguoiDung guide = saveUser("guide@test.local", "TOUR_GUIDE");
        for (NguoiDung u : new NguoiDung[]{guest, receptionist, fnb, guide}) {
            mvc.perform(get("/api/admin/staff").with(as(u)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("admin1@test.local"))));
            mvc.perform(get("/api/admin/roles").with(as(u))).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/staff/{id}", admin1.getId()).with(as(u))).andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("TC-UC03-04 | chưa đăng nhập gọi /api/admin/staff -> 401/403")
    void anonymousCannotListStaff() throws Exception {
        assertThat(mvc.perform(get("/api/admin/staff")).andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("TC-UC03-04 | RECEPTIONIST/GUEST gọi POST/PATCH/reset-password -> 403 và không có thay đổi dữ liệu")
    void nonAdminCannotMutate() throws Exception {
        for (NguoiDung u : new NguoiDung[]{guest, receptionist}) {
            create(u, "x-" + u.getId() + "@test.local", "RECEPTIONIST").andExpect(status().isForbidden());
            changeRole(u, receptionist, "ADMIN").andExpect(status().isForbidden());
            changeStatus(u, admin1, "DISABLED").andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/staff/{id}/reset-password", admin1.getId()).with(as(u))).andExpect(status().isForbidden());
        }
        assertThat(db.count(NguoiDung.class)).isEqualTo(5);
        assertThat(roleCodes(reload(receptionist))).containsExactly("RECEPTIONIST");
        assertThat(reload(admin1).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("TC-UC03-04 | ADMIN và MANAGER xem được danh sách staff (BaseResponsePaging) và danh mục vai trò (không có GUEST)")
    void adminAndManagerCanList() throws Exception {
        for (NguoiDung u : new NguoiDung[]{admin1, manager}) {
            mvc.perform(get("/api/admin/staff").param("page", "0").param("size", "10").with(as(u)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.data").isArray())
                    .andExpect(jsonPath("$.data.total").isNumber())
                    .andExpect(content().string(not(containsString("passwordHash"))));
            mvc.perform(get("/api/admin/roles").with(as(u)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[*].code", hasItems("RECEPTIONIST", "FNB_STAFF", "TOUR_GUIDE", "MANAGER", "ADMIN")))
                    .andExpect(jsonPath("$.data[*].code", not(hasItem("GUEST"))));
        }
    }

    @Test
    @DisplayName("UC03 | khách (GUEST) không xuất hiện trong danh sách staff")
    void guestNotInStaffList() throws Exception {
        MvcResult r = mvc.perform(get("/api/admin/staff").param("size", "100").with(as(admin1)))
                .andExpect(status().isOk()).andReturn();
        List<String> emails = read(r, "$.data.data[*].email");
        assertThat(emails).contains("admin1@test.local", "rec@test.local").doesNotContain("guest@test.local");
    }

    @Test
    @DisplayName("UC03 | id của GUEST trên các API staff -> 404 (không thao tác được tài khoản khách)")
    void guestIdIs404() throws Exception {
        mvc.perform(get("/api/admin/staff/{id}", guest.getId()).with(as(admin1))).andExpect(status().isNotFound());
        changeRole(admin1, guest, "RECEPTIONIST").andExpect(status().isNotFound());
        changeStatus(admin1, guest, "DISABLED").andExpect(status().isNotFound());
        assertThat(roleCodes(reload(guest))).containsExactly("GUEST");
        assertThat(reload(guest).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("TC-UC03-04 | BR03-3 | MANAGER tạo tài khoản ADMIN hoặc MANAGER -> 403; tạo RECEPTIONIST -> 201")
    void managerCannotCreateAdmin() throws Exception {
        create(manager, "newadmin@test.local", "ADMIN").andExpect(status().isForbidden());
        create(manager, "newmanager@test.local", "MANAGER").andExpect(status().isForbidden());
        assertThat(userByEmail("newadmin@test.local")).isEmpty();
        assertThat(userByEmail("newmanager@test.local")).isEmpty();

        create(manager, "newrec@test.local", "RECEPTIONIST").andExpect(status().isCreated());
        assertThat(userByEmail("newrec@test.local")).isPresent();
    }

    @Test
    @DisplayName("TC-UC03-04 | BR03-3 | MANAGER không nâng quyền lên ADMIN/MANAGER, không sửa/khóa/reset ADMIN -> 403")
    void managerCannotTouchAdmins() throws Exception {
        changeRole(manager, receptionist, "ADMIN").andExpect(status().isForbidden());
        changeRole(manager, receptionist, "MANAGER").andExpect(status().isForbidden());
        changeRole(manager, admin1, "RECEPTIONIST").andExpect(status().isForbidden());
        changeStatus(manager, admin1, "DISABLED").andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/staff/{id}", admin1.getId()).with(as(manager)).contentType(MediaType.APPLICATION_JSON)
                .content(json("fullName", "Đổi tên admin", "phone", "0900000000"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/staff/{id}/reset-password", admin1.getId()).with(as(manager))).andExpect(status().isForbidden());

        assertThat(roleCodes(reload(receptionist))).containsExactly("RECEPTIONIST");
        assertThat(roleCodes(reload(admin1))).containsExactly("ADMIN");
        assertThat(reload(admin1).getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(reload(admin1).getFullName()).isNotEqualTo("Đổi tên admin");
    }

    @Test
    @DisplayName("TC-UC03-04 | MANAGER đổi vai trò RECEPTIONIST -> FNB_STAFF được phép (200)")
    void managerCanManageLowerStaff() throws Exception {
        changeRole(manager, receptionist, "FNB_STAFF").andExpect(status().isOk());
        assertThat(roleCodes(reload(receptionist))).containsExactly("FNB_STAFF");
    }

    // ================================================================== TC-UC03-06 / tạo staff

    @Test
    @DisplayName("TC-UC03-06 | BR-BIZ-01 | tạo staff: 201, mật khẩu tạm 12 ký tự mạnh, lưu BCrypt(12), mustChangePassword=true, ACTIVE, gửi email")
    void createStaffHashesTemporaryPassword() throws Exception {
        MvcResult r = create(admin1, "NewStaff@Test.Local", "RECEPTIONIST")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("RECEPTIONIST"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andReturn();
        String temp = read(r, "$.data.temporaryPassword");
        assertThat(temp).as("mật khẩu tạm 12 ký tự thỏa StrongPassword").hasSize(12);
        assertThat(StrongPasswordValidator.isStrong(temp)).isTrue();

        NguoiDung saved = userByEmail("newstaff@test.local").orElseThrow();
        assertThat(saved.getEmail()).as("email chuẩn hóa chữ thường").isEqualTo("newstaff@test.local");
        assertThat(saved.getPasswordHash()).as("BCrypt cost 12 (BR-BIZ-01)").startsWith("$2a$12$").doesNotContain(temp);
        assertThat(passwordEncoder.matches(temp, saved.getPasswordHash())).isTrue();
        assertThat(saved.getMustChangePassword()).isTrue();
        assertThat(saved.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(saved.getEmailVerifiedAt()).isNotNull();
        assertThat(roleCodes(saved)).containsExactly("RECEPTIONIST");
        assertThat(emails.sentTo("newstaff@test.local")).as("gửi email cấp tài khoản").isNotEmpty();
    }

    @Test
    @DisplayName("TC-UC03-06 | ngoài dev mode: response KHÔNG có temporaryPassword (chỉ gửi qua email)")
    void temporaryPasswordHiddenOutsideDevMode() throws Exception {
        emails.setDevMode(false);
        create(admin1, "prodstaff@test.local", "FNB_STAFF")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.temporaryPassword").doesNotExist());
        assertThat(emails.sentTo("prodstaff@test.local")).isNotEmpty();
    }

    @Test
    @DisplayName("TC-UC03-06 | 2 lần tạo staff sinh 2 mật khẩu tạm khác nhau (SecureRandom)")
    void temporaryPasswordsAreRandom() throws Exception {
        String p1 = read(create(admin1, "s1@test.local", "TOUR_GUIDE").andExpect(status().isCreated()).andReturn(), "$.data.temporaryPassword");
        String p2 = read(create(admin1, "s2@test.local", "TOUR_GUIDE").andExpect(status().isCreated()).andReturn(), "$.data.temporaryPassword");
        assertThat(p1).isNotEqualTo(p2);
    }

    @Test
    @DisplayName("TC-UC03-05 | BR-DATA-07 | email trùng (kể cả khác hoa/thường, trùng với khách) -> 409, không tạo thêm")
    void duplicateEmail409() throws Exception {
        create(admin1, "rec@test.local", "RECEPTIONIST").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(409));
        create(admin1, "REC@Test.Local", "RECEPTIONIST").andExpect(status().isConflict());
        create(admin1, "guest@test.local", "RECEPTIONIST").andExpect(status().isConflict());
        assertThat(db.count(NguoiDung.class)).isEqualTo(5);
    }

    @Test
    @DisplayName("UC03 | roleCode GUEST / không tồn tại / thiếu -> 400; email sai định dạng -> 400")
    void invalidRoleCode400() throws Exception {
        create(admin1, "g1@test.local", "GUEST").andExpect(status().isBadRequest());
        create(admin1, "g2@test.local", "HACKER").andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/staff").with(as(admin1)).contentType(MediaType.APPLICATION_JSON)
                .content(json("fullName", "A", "email", "g3@test.local"))).andExpect(status().isBadRequest());
        create(admin1, "khong-phai-email", "RECEPTIONIST").andExpect(status().isBadRequest());
        assertThat(db.count(NguoiDung.class)).isEqualTo(5);
    }

    // ================================================================== TC-UC03-01 một vai trò

    @Test
    @DisplayName("TC-UC03-01 | BR-BIZ-05 | gán vai trò mới THAY THẾ vai trò cũ -> đúng 1 vai trò")
    void roleChangeReplaces() throws Exception {
        changeRole(admin1, receptionist, "TOUR_GUIDE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("TOUR_GUIDE"));
        assertThat(roleCodes(reload(receptionist))).containsExactly("TOUR_GUIDE");
    }

    @Test
    @DisplayName("TC-UC03-01 | BR-BIZ-05 | dữ liệu cũ có 2 vai trò -> sau khi gán còn đúng 1")
    void legacyMultiRoleCollapsed() throws Exception {
        receptionist.setRoles(new HashSet<>(Set.of(roles.get("RECEPTIONIST"), roles.get("FNB_STAFF"))));
        changeRole(admin1, receptionist, "MANAGER").andExpect(status().isOk());
        assertThat(roleCodes(reload(receptionist))).containsExactly("MANAGER");
    }

    // ================================================================== TC-UC03-02 tự vô hiệu hóa / >= 2 ADMIN

    @Test
    @DisplayName("TC-UC03-02 | BR-BIZ-06 | ADMIN tự vô hiệu hóa chính mình -> 400; tự đổi vai trò -> 400")
    void cannotDisableOrDemoteSelf() throws Exception {
        saveUser("admin3@test.local", "ADMIN");
        changeStatus(admin1, admin1, "DISABLED").andExpect(status().isBadRequest());
        changeRole(admin1, admin1, "MANAGER").andExpect(status().isBadRequest());
        assertThat(reload(admin1).getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(roleCodes(reload(admin1))).containsExactly("ADMIN");
    }

    @Test
    @DisplayName("TC-UC03-02 | BR-BIZ-06 | chỉ còn 2 ADMIN ACTIVE: vô hiệu hóa 1 ADMIN -> 409")
    void keepAtLeastTwoAdminsOnDisable() throws Exception {
        changeStatus(admin1, admin2, "DISABLED").andExpect(status().isConflict());
        assertThat(reload(admin2).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("TC-UC03-02 | BR-BIZ-06 | chỉ còn 2 ADMIN ACTIVE: hạ vai trò 1 ADMIN -> 409")
    void keepAtLeastTwoAdminsOnDemote() throws Exception {
        changeRole(admin1, admin2, "MANAGER").andExpect(status().isConflict());
        assertThat(roleCodes(reload(admin2))).containsExactly("ADMIN");
    }

    @Test
    @DisplayName("TC-UC03-02 | ADMIN bị DISABLED không được tính: 2 ACTIVE + 1 DISABLED -> vẫn 409")
    void disabledAdminsNotCounted() throws Exception {
        saveUser("admin3@test.local", "ADMIN", UserStatus.DISABLED);
        changeStatus(admin1, admin2, "DISABLED").andExpect(status().isConflict());
    }

    @Test
    @DisplayName("TC-UC03-02 | có 3 ADMIN ACTIVE: vô hiệu hóa 1 -> 200, DISABLED, thu hồi refresh token")
    void disableAdminWhenThreeAdmins() throws Exception {
        saveUser("admin3@test.local", "ADMIN");
        RefreshToken t = tokenFor(admin2);
        changeStatus(admin1, admin2, "DISABLED").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DISABLED"));
        assertThat(reload(admin2).getStatus()).isEqualTo(UserStatus.DISABLED);
        assertThat(t.getRevokedAt()).as("DISABLED -> revokeAllForUser").isNotNull();
    }

    @Test
    @DisplayName("UC03 | status chỉ nhận ACTIVE|DISABLED: LOCKED/ANONYMIZED/sai -> 400")
    void statusWhitelist() throws Exception {
        changeStatus(admin1, receptionist, "LOCKED").andExpect(status().isBadRequest());
        changeStatus(admin1, receptionist, "ANONYMIZED").andExpect(status().isBadRequest());
        changeStatus(admin1, receptionist, "XYZ").andExpect(status().isBadRequest());
        assertThat(reload(receptionist).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("TC-UC01-02 | BR-BIZ-02 | Admin mở khóa (LOCKED -> ACTIVE): reset failedLoginCount=0, lockedUntil=null")
    void adminUnlocksLockedAccount() throws Exception {
        receptionist.setStatus(UserStatus.LOCKED);
        receptionist.setFailedLoginCount(10);
        receptionist.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        changeStatus(admin1, receptionist, "ACTIVE").andExpect(status().isOk());
        NguoiDung r = reload(receptionist);
        assertThat(r.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(r.getFailedLoginCount()).isZero();
        assertThat(r.getLockedUntil()).isNull();
    }

    // ================================================================== reset mật khẩu

    @Test
    @DisplayName("TC-UC03-06 | reset-password: hash mới BCrypt, mustChangePassword=true, thu hồi token, email; temporaryPassword chỉ ở dev mode")
    void resetPassword() throws Exception {
        String oldHash = receptionist.getPasswordHash();
        RefreshToken t = tokenFor(receptionist);
        MvcResult r = mvc.perform(post("/api/admin/staff/{id}/reset-password", receptionist.getId()).with(as(admin1)))
                .andExpect(status().isOk()).andReturn();
        String temp = read(r, "$.data.temporaryPassword");
        NguoiDung u = reload(receptionist);
        assertThat(u.getPasswordHash()).isNotEqualTo(oldHash).startsWith("$2a$12$");
        assertThat(passwordEncoder.matches(temp, u.getPasswordHash())).isTrue();
        assertThat(u.getMustChangePassword()).isTrue();
        assertThat(t.getRevokedAt()).isNotNull();
        assertThat(emails.sentTo("rec@test.local")).isNotEmpty();

        emails.setDevMode(false);
        mvc.perform(post("/api/admin/staff/{id}/reset-password", receptionist.getId()).with(as(admin1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.temporaryPassword").doesNotExist());
    }

    // ================================================================== TC-UC03-03 audit

    @Test
    @DisplayName("TC-UC03-03 | BR-LEGAL-05 | audit STAFF_CREATE/UPDATE/ROLE_CHANGE/STATUS_CHANGE/PASSWORD_RESET: đúng actor, target NGUOI_DUNG, không PII")
    void auditTrail() throws Exception {
        saveUser("admin3@test.local", "ADMIN");
        String newId = read(create(admin1, "audit-staff@test.local", "RECEPTIONIST").andExpect(status().isCreated()).andReturn(), "$.data.id");
        mvc.perform(put("/api/admin/staff/{id}", newId).with(as(admin1)).contentType(MediaType.APPLICATION_JSON)
                .content(json("fullName", "Tên Đã Sửa", "phone", "0933444555"))).andExpect(status().isOk());
        NguoiDung created = db.find(NguoiDung.class, newId);
        changeRole(admin1, created, "FNB_STAFF").andExpect(status().isOk());
        mvc.perform(post("/api/admin/staff/{id}/reset-password", newId).with(as(admin1))).andExpect(status().isOk());
        changeStatus(admin1, created, "DISABLED").andExpect(status().isOk());

        for (AuditAction a : new AuditAction[]{AuditAction.STAFF_CREATE, AuditAction.STAFF_UPDATE, AuditAction.STAFF_ROLE_CHANGE,
                AuditAction.STAFF_STATUS_CHANGE, AuditAction.STAFF_PASSWORD_RESET}) {
            List<NhatKyKiemToan> logs = audits(a);
            assertThat(logs).as("audit %s", a).hasSize(1);
            NhatKyKiemToan log = logs.get(0);
            assertThat(log.getActorId()).isEqualTo(admin1.getId());
            assertThat(log.getActorRole()).isEqualTo("ADMIN");
            assertThat(log.getTargetType()).isEqualTo("NGUOI_DUNG");
            assertThat(log.getTargetId()).isEqualTo(newId);
            assertThat(String.valueOf(log.getDetail()))
                    .doesNotContain("audit-staff@test.local").doesNotContain("0933444555").doesNotContain("0911222333")
                    .doesNotContain("Tên Đã Sửa").doesNotContain("$2a$");
        }
    }

    @Test
    @DisplayName("TC-UC03-03 | thao tác bị từ chối (403/409) không ghi audit thay đổi")
    void noAuditOnRejectedAction() throws Exception {
        changeStatus(admin1, admin2, "DISABLED").andExpect(status().isConflict());
        create(manager, "x@test.local", "ADMIN").andExpect(status().isForbidden());
        assertThat(audits(AuditAction.STAFF_STATUS_CHANGE)).isEmpty();
        assertThat(audits(AuditAction.STAFF_CREATE)).isEmpty();
    }
}
