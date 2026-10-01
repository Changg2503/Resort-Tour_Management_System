package com.dev.backend.contract.idor;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static com.dev.backend.support.TestUsers.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev A: sửa 2 lỗ hổng IDOR + đổi mật khẩu + MustChangePasswordInterceptor (TEAM_CONTRACT mục 4.1).
 * <p>
 * Phụ thuộc (theo contract, KHÔNG tham chiếu trực tiếp tên lớp — test chỉ gọi HTTP):
 * <ul>
 *   <li>NguoiDungController: GET/PUT /api/user/me, POST /api/user/me/change-password, GET /api/user/user/{id}; XÓA POST /api/user/update</li>
 *   <li>NguoiDungService (+ @PreAuthorize/kiểm tra chủ sở hữu), dto ChangePasswordRequest{currentPassword,newPassword}, UpdateNguoiDungRequest{fullName,phone}</li>
 *   <li>security/MustChangePasswordInterceptor + config/WebMvcConfig (đăng ký interceptor cho /api/**)</li>
 *   <li>RefreshTokenService.revokeAllForUser (impl của Dev C: RefreshTokenServiceImpl -> RefreshTokenRepository)</li>
 *   <li>AuditAction.PROFILE_UPDATE, PASSWORD_CHANGED</li>
 * </ul>
 * Trạng thái: chờ merge code Dev A (+ RefreshTokenServiceImpl của Dev C). Chạy: runtests.sh &lt;backend&gt; contract.idor
 */
@Tag("contract")
class UserSelfServiceContractTest extends AbstractApiTest {

    NguoiDung a;
    NguoiDung b;

    @BeforeEach
    void seed() {
        a = saveUser("a@test.local", "GUEST");
        a.setFullName("Khách A");
        a.setPhone("0901111111");
        b = saveUser("b@test.local", "GUEST");
        b.setFullName("Khách B");
        b.setPhone("0902222222");
    }

    // ------------------------------------------------------------------ IDOR #1: GET /api/user/user/{id}

    @Test
    @DisplayName("TC-UC03-04 | IDOR | user A xem GET /api/user/user/{idB} -> 403, không lộ dữ liệu B")
    void userCannotReadOtherUser() throws Exception {
        mvc.perform(get("/api/user/user/{id}", b.getId()).with(as(a)))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("b@test.local"))))
                .andExpect(content().string(not(containsString("0902222222"))));
    }

    @Test
    @DisplayName("TC-UC03-04 | IDOR | nhân viên thường (RECEPTIONIST) xem user khác -> 403")
    void staffCannotReadOtherUser() throws Exception {
        NguoiDung rec = saveUser("rec@test.local", "RECEPTIONIST");
        mvc.perform(get("/api/user/user/{id}", b.getId()).with(as(rec)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-UC03-04 | IDOR | ADMIN và MANAGER xem được user khác (200); chính chủ xem được mình")
    void adminManagerAndOwnerCanRead() throws Exception {
        NguoiDung admin = saveUser("admin@test.local", "ADMIN");
        NguoiDung manager = saveUser("manager@test.local", "MANAGER");
        for (NguoiDung viewer : new NguoiDung[]{admin, manager, b}) {
            mvc.perform(get("/api/user/user/{id}", b.getId()).with(as(viewer)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(b.getId()))
                    .andExpect(jsonPath("$.data.email").value("b@test.local"))
                    .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        }
    }

    @Test
    @DisplayName("TC-UC03-04 | IDOR | ADMIN xem id không tồn tại -> 404 (HTTP status thật, không phải 200 + code 404)")
    void unknownIdIs404() throws Exception {
        NguoiDung admin = saveUser("admin@test.local", "ADMIN");
        mvc.perform(get("/api/user/user/{id}", "00000000-0000-4000-8000-000000000000").with(as(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("IDOR | chưa đăng nhập gọi /api/user/** -> 401/403")
    void anonymousRejected() throws Exception {
        int s = mvc.perform(get("/api/user/user/{id}", b.getId())).andReturn().getResponse().getStatus();
        assertThat(s).isIn(401, 403);
        s = mvc.perform(get("/api/user/me")).andReturn().getResponse().getStatus();
        assertThat(s).isIn(401, 403);
    }

    // ------------------------------------------------------------------ IDOR #2: POST /api/user/update đã bị xóa

    @Test
    @DisplayName("TC-UC03-04 | IDOR | POST /api/user/update (nguồn IDOR cũ) không còn: 404/405, mật khẩu/email của B không đổi")
    void legacyUpdateEndpointRemoved() throws Exception {
        String oldHash = b.getPasswordHash();
        MvcResult r = mvc.perform(post("/api/user/update").with(as(a))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "b@test.local", "fullName", "Hacked", "phone", "0900000000", "password", "Hacked123")))
                .andReturn();
        assertThat(r.getResponse().getStatus())
                .as("endpoint cũ phải bị xóa (404/405). Lưu ý BUG-P0-01: GlobalExceptionHandler hiện biến 404/405 thành 500")
                .isIn(404, 405);
        assertThat(reload(b).getPasswordHash()).isEqualTo(oldHash);
        assertThat(reload(b).getFullName()).isEqualTo("Khách B");
    }

    // ------------------------------------------------------------------ /api/user/me

    @Test
    @DisplayName("IDOR | GET /api/user/me trả đúng dữ liệu của chính người gọi (+ mustChangePassword), không có passwordHash")
    void getMe() throws Exception {
        mvc.perform(get("/api/user/me").with(as(a)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(a.getId()))
                .andExpect(jsonPath("$.data.email").value("a@test.local"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(false))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(content().string(not(containsString("$2a$"))));
    }

    @Test
    @DisplayName("IDOR | PUT /api/user/me chỉ sửa chính mình: body chứa id/email của B bị bỏ qua; audit PROFILE_UPDATE")
    void putMeOnlyUpdatesSelf() throws Exception {
        mvc.perform(put("/api/user/me").with(as(a))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("id", b.getId(), "email", "b@test.local", "fullName", "Tên Mới A", "phone", "0987654321",
                                "password", "Hacked123", "status", "ACTIVE", "roles", "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Tên Mới A"));

        NguoiDung a2 = reload(a);
        assertThat(a2.getFullName()).isEqualTo("Tên Mới A");
        assertThat(a2.getPhone()).isEqualTo("0987654321");
        assertThat(a2.getEmail()).as("không đổi email qua PUT /me").isEqualTo("a@test.local");
        assertThat(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, a2.getPasswordHash())).as("không đổi mật khẩu qua PUT /me").isTrue();
        assertThat(a2.getRoles()).extracting("code").containsExactly("GUEST");

        NguoiDung b2 = reload(b);
        assertThat(b2.getFullName()).isEqualTo("Khách B");
        assertThat(b2.getPhone()).isEqualTo("0902222222");

        assertThat(audits(AuditAction.PROFILE_UPDATE)).singleElement().satisfies(log -> {
            assertThat(log.getActorId()).isEqualTo(a.getId());
            assertThat(log.getTargetId()).isEqualTo(a.getId());
            assertNoPii(log, "0987654321", "a@test.local", "Tên Mới A");
        });
    }

    @Test
    @DisplayName("PUT /api/user/me validate: fullName trống -> 400; phone sai định dạng -> 400; dữ liệu không đổi")
    void putMeValidation() throws Exception {
        mvc.perform(put("/api/user/me").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "", "phone", "0901111111")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/user/me").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "A", "phone", "12345")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/user/me").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "x".repeat(151))))
                .andExpect(status().isBadRequest());
        assertThat(reload(a).getFullName()).isEqualTo("Khách A");
    }

    // ------------------------------------------------------------------ đổi mật khẩu

    @Test
    @DisplayName("IDOR | change-password sai mật khẩu hiện tại -> 400, hash không đổi, không audit PASSWORD_CHANGED")
    void changePasswordWrongCurrent() throws Exception {
        String oldHash = a.getPasswordHash();
        mvc.perform(post("/api/user/me/change-password").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("currentPassword", "SaiMatKhau1", "newPassword", "MatKhauMoi9")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
        assertThat(reload(a).getPasswordHash()).isEqualTo(oldHash);
        assertThat(audits(AuditAction.PASSWORD_CHANGED)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC01-01 | change-password: mật khẩu mới yếu -> 400; trùng mật khẩu cũ -> 400")
    void changePasswordWeakOrSame() throws Exception {
        mvc.perform(post("/api/user/me/change-password").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("currentPassword", TestUsers.DEFAULT_PASSWORD, "newPassword", "abc12345")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/user/me/change-password").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("currentPassword", TestUsers.DEFAULT_PASSWORD, "newPassword", TestUsers.DEFAULT_PASSWORD)))
                .andExpect(status().isBadRequest());
        assertThat(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, reload(a).getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("IDOR | change-password thành công: hash mới (BCrypt), mustChangePassword=false, thu hồi mọi refresh token, audit PASSWORD_CHANGED")
    void changePasswordSuccess() throws Exception {
        a.setMustChangePassword(true);
        RefreshToken t1 = db.save(RefreshToken.builder().nguoiDung(a).tokenHash("h-a-1").expiresAt(LocalDateTime.now().plusDays(7)).build());
        RefreshToken tb = db.save(RefreshToken.builder().nguoiDung(b).tokenHash("h-b-1").expiresAt(LocalDateTime.now().plusDays(7)).build());

        mvc.perform(post("/api/user/me/change-password").with(as(a)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("currentPassword", TestUsers.DEFAULT_PASSWORD, "newPassword", "MatKhauMoi9")))
                .andExpect(status().isOk());

        NguoiDung a2 = reload(a);
        assertThat(a2.getPasswordHash()).startsWith("$2").isNotEqualTo("MatKhauMoi9");
        assertThat(passwordEncoder.matches("MatKhauMoi9", a2.getPasswordHash())).isTrue();
        assertThat(a2.getMustChangePassword()).isFalse();
        assertThat(t1.getRevokedAt()).as("refresh token của A bị thu hồi").isNotNull();
        assertThat(tb.getRevokedAt()).as("refresh token của B giữ nguyên").isNull();
        assertThat(audits(AuditAction.PASSWORD_CHANGED)).singleElement().satisfies(log -> {
            assertThat(log.getTargetId()).isEqualTo(a.getId());
            assertNoPii(log, "MatKhauMoi9", TestUsers.DEFAULT_PASSWORD, "a@test.local");
        });
    }

    // ------------------------------------------------------------------ MustChangePasswordInterceptor

    @Test
    @DisplayName("TC-UC03-06 | mustChangePassword=true chặn API khác -> 403 data=PASSWORD_CHANGE_REQUIRED")
    void mustChangePasswordBlocksOtherApis() throws Exception {
        NguoiDung staff = saveUser("newstaff@test.local", "ADMIN");
        staff.setMustChangePassword(true);

        mvc.perform(get("/api/admin/staff").with(as(staff)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.data").value("PASSWORD_CHANGE_REQUIRED"))
                .andExpect(jsonPath("$.msg").value(containsString("đổi mật khẩu")));
        mvc.perform(get("/api/user/user/{id}", staff.getId()).with(as(staff)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.data").value("PASSWORD_CHANGE_REQUIRED"));
        mvc.perform(put("/api/user/me").with(as(staff)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "X")))
                .andExpect(status().isForbidden());
        assertThat(reload(staff).getFullName()).isNotEqualTo("X");
    }

    @Test
    @DisplayName("TC-UC03-06 | mustChangePassword=true vẫn được: GET /api/user/me, POST change-password, /api/auth/logout")
    void mustChangePasswordAllowList() throws Exception {
        NguoiDung staff = saveUser("newstaff@test.local", "RECEPTIONIST");
        staff.setMustChangePassword(true);

        mvc.perform(get("/api/user/me").with(as(staff)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));
        int logout = mvc.perform(post("/api/auth/logout").with(as(staff))).andReturn().getResponse().getStatus();
        assertThat(logout).isNotEqualTo(403);
        mvc.perform(post("/api/user/me/change-password").with(as(staff)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("currentPassword", TestUsers.DEFAULT_PASSWORD, "newPassword", "MatKhauMoi9")))
                .andExpect(status().isOk());
        assertThat(reload(staff).getMustChangePassword()).isFalse();
    }

    static void assertNoPii(NhatKyKiemToan log, String... pii) {
        String d = String.valueOf(log.getDetail());
        for (String p : pii) assertThat(d).as("audit detail không chứa PII").doesNotContain(p);
    }
}
