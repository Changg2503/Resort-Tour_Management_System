package com.dev.backend.contract.review;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;

import static com.dev.backend.support.TestUsers.as;
import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Reviewer wave 1:
 * <ul>
 *   <li>W1-m4 (Dev C, đang làm): resend-verification có cooldown theo email (60s) — trong cooldown KHÔNG sinh token mới,
 *       KHÔNG gửi email mới, nhưng vẫn trả 200 cùng thông điệp chung (chống dò email).</li>
 *   <li>W1-m6 (Dev A, devA@9911f63): change-password sai mật khẩu hiện tại dùng CHUNG bộ đếm failedLoginCount/lockedUntil với
 *       đăng nhập (BR-BIZ-02): lần 1–4 -> 400, lần 5 -> 423 + khóa tạm 15'; đang khóa -> 423 kể cả mật khẩu đúng, và login cũng 423.</li>
 * </ul>
 */
@Tag("contract")
class AccountAbuseReviewTest extends AbstractApiTest {

    // ================================================================== W1-m6

    ResultActions changePassword(NguoiDung u, String current) throws Exception {
        return mvc.perform(post("/api/user/me/change-password").with(as(u)).contentType(MediaType.APPLICATION_JSON)
                .content(json("currentPassword", current, "newPassword", "MatKhauMoi9")));
    }

    @Test
    @DisplayName("W1-m6 | BR-BIZ-02 | đổi mật khẩu sai hiện tại 4 lần -> 400; lần 5 -> 423 + lockedUntil ~15'; audit ACCOUNT_TEMP_LOCKED")
    void changePasswordLockout() throws Exception {
        NguoiDung u = saveUser("cp@test.local", "GUEST");
        for (int i = 1; i <= 4; i++) {
            changePassword(u, "SaiMatKhau" + i).andExpect(status().isBadRequest());
        }
        assertThat(reload(u).getFailedLoginCount()).isEqualTo(4);
        changePassword(u, "SaiMatKhau5").andExpect(status().isLocked()).andExpect(jsonPath("$.code").value(423));
        assertThat(reload(u).getLockedUntil()).isBetween(LocalDateTime.now().plusMinutes(14), LocalDateTime.now().plusMinutes(16));
        assertThat(audits(AuditAction.ACCOUNT_TEMP_LOCKED)).hasSize(1);
        assertThat(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, reload(u).getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("W1-m6 | đang khóa tạm: đổi mật khẩu với mật khẩu ĐÚNG -> 423 (không so mật khẩu); đăng nhập cũng 423")
    void lockedBlocksChangePasswordAndLogin() throws Exception {
        NguoiDung u = saveUser("cp2@test.local", "GUEST");
        u.setFailedLoginCount(5);
        u.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        changePassword(u, TestUsers.DEFAULT_PASSWORD).andExpect(status().isLocked());
        assertThat(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, reload(u).getPasswordHash())).as("mật khẩu không đổi").isTrue();
        mvc.perform(post("/api/auth/login").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "cp2@test.local", "password", TestUsers.DEFAULT_PASSWORD)))
                .andExpect(status().isLocked());
    }

    @Test
    @DisplayName("W1-m6 | đổi mật khẩu đúng sau vài lần sai -> 200 và reset bộ đếm")
    void successResetsCounter() throws Exception {
        NguoiDung u = saveUser("cp3@test.local", "GUEST");
        changePassword(u, "SaiMatKhau1").andExpect(status().isBadRequest());
        changePassword(u, "SaiMatKhau2").andExpect(status().isBadRequest());
        changePassword(u, TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk());
        assertThat(reload(u).getFailedLoginCount()).isZero();
        assertThat(reload(u).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    // ================================================================== W1-m4

    ResultActions resend(String email, String clientIp) throws Exception {
        return mvc.perform(post("/api/auth/resend-verification").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email)));
    }

    @Test
    @DisplayName("W1-m4 | resend-verification gọi liên tiếp trong cooldown: vẫn 200 cùng thông điệp, KHÔNG sinh token mới, KHÔNG gửi thêm email")
    void resendCooldown() throws Exception {
        String clientIp = TestUsers.randomIp();
        mvc.perform(post("/api/auth/register").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "victim@test.local", "password", "Passw0rdOK", "fullName", "Nạn Nhân")))
                .andExpect(status().isCreated());
        String tokenHash = userByEmail("victim@test.local").orElseThrow().getVerificationToken();
        int mailsAfterRegister = emails.sentTo("victim@test.local").size();

        String msg1 = read(resend("victim@test.local", clientIp).andExpect(status().isOk()).andReturn(), "$.msg");
        String msg2 = read(resend("victim@test.local", clientIp).andExpect(status().isOk()).andReturn(), "$.msg");
        for (int i = 0; i < 8; i++) resend("victim@test.local", clientIp).andExpect(status().isOk());
        String msgUnknown = read(resend("khong-ton-tai@test.local", clientIp).andExpect(status().isOk()).andReturn(), "$.msg");

        assertThat(msg2).isEqualTo(msg1).isEqualTo(msgUnknown);
        assertThat(emails.sentTo("victim@test.local")).as("không spam hộp thư trong cooldown").hasSize(mailsAfterRegister);
        assertThat(userByEmail("victim@test.local").orElseThrow().getVerificationToken()).isEqualTo(tokenHash);
    }

    @Test
    @DisplayName("W1-m4 | hết cooldown (> 60s) -> resend sinh token mới và gửi email")
    void resendAfterCooldown() throws Exception {
        String clientIp = TestUsers.randomIp();
        mvc.perform(post("/api/auth/register").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "late@test.local", "password", "Passw0rdOK", "fullName", "Khách")))
                .andExpect(status().isCreated());
        NguoiDung u = userByEmail("late@test.local").orElseThrow();
        String tokenHash = u.getVerificationToken();
        int mails = emails.sentTo("late@test.local").size();
        TestUsers.ageVerification(u, 2);

        resend("late@test.local", clientIp).andExpect(status().isOk());
        assertThat(reload(u).getVerificationToken()).isNotEqualTo(tokenHash);
        assertThat(emails.sentTo("late@test.local")).hasSize(mails + 1);
    }
}
