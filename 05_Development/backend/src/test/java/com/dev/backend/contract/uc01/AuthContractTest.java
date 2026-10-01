package com.dev.backend.contract.uc01;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev C: UC01 Đăng ký & Đăng nhập bảo mật (TEAM_CONTRACT mục 4.4).
 * <p>
 * Phụ thuộc (qua HTTP, không tham chiếu tên lớp): controller/AuthController (/api/auth/register|verify-email|
 * resend-verification|login|refresh|logout), service/impl/AuthServiceImpl, service/impl/RefreshTokenServiceImpl,
 * security/RateLimitFilter (đo ở RateLimitContractTest), config/SecurityConfig (BCrypt 12, entry point 401),
 * dto RegisterRequest{email,password,fullName,phone}, RegisterResponse{user,message,devVerificationLink?},
 * LoginResponse{accessToken,tokenType,expiresIn,email,fullName,phone,vaiTro[],lastLoginAt,mustChangePassword},
 * cookie refresh_token (HttpOnly; SameSite=Strict; Path=/api/auth; Max-Age=604800).
 * <p>
 * Giả định: bộ đếm sai mật khẩu CỘNG DỒN (không reset khi hết khóa tạm), chỉ reset khi đăng nhập đúng / Admin mở khóa;
 * token xác thực lấy từ devVerificationLink (dev mode) dạng .../verify-email?token=XXX.
 * Trạng thái: chờ merge code Dev C. Chạy: runtests.sh &lt;backend&gt; contract.uc01
 */
@Tag("contract")
class AuthContractTest extends AbstractApiTest {

    static final Pattern REFRESH_COOKIE = Pattern.compile("refresh_token=([^;]*)");
    static final Pattern TOKEN_IN_LINK = Pattern.compile("[?&]token=([^&\\s\"]+)");

    /** Mỗi test một IP riêng -> không đụng giới hạn 100 req/phút/IP của RateLimitFilter. */
    String clientIp;

    @BeforeEach
    void newIp() {
        clientIp = TestUsers.randomIp();
    }

    // ------------------------------------------------------------------ helpers

    ResultActions register(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/register").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "password", password, "fullName", "Khách Đăng Ký", "phone", "0901234567")));
    }

    ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "password", password)));
    }

    ResultActions refresh(String cookieValue) throws Exception {
        var req = post("/api/auth/refresh").with(ip(clientIp));
        if (cookieValue != null) req.cookie(new Cookie("refresh_token", cookieValue));
        return mvc.perform(req);
    }

    static String setCookie(MvcResult r) {
        List<String> all = r.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        return all.stream().filter(h -> h.startsWith("refresh_token=")).findFirst()
                .orElseThrow(() -> new AssertionError("Không có Set-Cookie refresh_token, headers=" + all));
    }

    static String cookieValue(MvcResult r) {
        Matcher m = REFRESH_COOKIE.matcher(setCookie(r));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }

    static long jwtClaim(String jwt, String claim) {
        String payload = new String(Base64.getUrlDecoder().decode(jwt.split("\\.")[1]), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"" + claim + "\"\\s*:\\s*(\\d+)").matcher(payload);
        assertThat(m.find()).as("claim %s trong %s", claim, payload).isTrue();
        return Long.parseLong(m.group(1));
    }

    NguoiDung activeUser(String email) {
        return saveUser(email, "GUEST");
    }

    String verificationToken(MvcResult registerResult) {
        String link = read(registerResult, "$.data.devVerificationLink");
        assertThat(link).contains("/verify-email?token=");
        Matcher m = TOKEN_IN_LINK.matcher(link);
        assertThat(m.find()).isTrue();
        return java.net.URLDecoder.decode(m.group(1), StandardCharsets.UTF_8);
    }

    // ================================================================== TC-UC01-01 mật khẩu + BCrypt

    @Test
    @DisplayName("TC-UC01-01 | BR01-1 | đăng ký mật khẩu yếu (thiếu hoa/số, < 8 ký tự) -> 400, không tạo tài khoản")
    void registerWeakPassword400() throws Exception {
        for (String weak : new String[]{"abcdefg1", "ABCDEFG1", "Abcdefgh", "Ab1", "Aa1" + "x".repeat(62)}) {
            register("weak@test.local", weak).andExpect(status().isBadRequest());
        }
        assertThat(userByEmail("weak@test.local")).isEmpty();
    }

    @Test
    @DisplayName("TC-UC01-01 | BR-BIZ-01 | mật khẩu lưu BCrypt cost 12 ($2a$12$), không lưu plaintext")
    void registerStoresBcrypt12() throws Exception {
        register("bcrypt@test.local", "Passw0rdOK").andExpect(status().isCreated());
        NguoiDung u = userByEmail("bcrypt@test.local").orElseThrow();
        assertThat(u.getPasswordHash()).startsWith("$2a$12$").doesNotContain("Passw0rdOK").hasSize(60);
        assertThat(passwordEncoder.matches("Passw0rdOK", u.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.encode("Xyz12345")).as("bean PasswordEncoder dùng strength 12").startsWith("$2a$12$");
    }

    // ================================================================== TC-UC01-05 / 06

    @Test
    @DisplayName("TC-UC01-05 | BR-DATA-05 | tài khoản mới có id dạng UUID")
    void registerUuid() throws Exception {
        register("uuid@test.local", "Passw0rdOK")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.id").value(matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")));
    }

    @Test
    @DisplayName("TC-UC01-06 | BR-DATA-07 | email trùng -> 409; khác hoa/thường vẫn 409; email lưu dạng chữ thường")
    void duplicateEmail409() throws Exception {
        register("Mixed.Case@Test.Local", "Passw0rdOK").andExpect(status().isCreated());
        assertThat(userByEmail("mixed.case@test.local").orElseThrow().getEmail()).isEqualTo("mixed.case@test.local");

        register("mixed.case@test.local", "Passw0rdOK").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(409));
        register("MIXED.CASE@TEST.LOCAL", "Passw0rdOK").andExpect(status().isConflict());
        register("  mixed.case@test.local ", "Passw0rdOK").andExpect(result ->
                assertThat(result.getResponse().getStatus()).isIn(400, 409));
        assertThat(db.all(NguoiDung.class).stream().filter(x -> x.getEmail().equalsIgnoreCase("mixed.case@test.local"))).hasSize(1);
    }

    // ================================================================== TC-UC01-04 xác thực email

    @Test
    @DisplayName("TC-UC01-04 | BR-BIZ-04 | đăng ký -> 201, PENDING_VERIFICATION, KHÔNG cấp JWT, gửi email link xác thực, audit REGISTER")
    void registerPendingNoJwt() throws Exception {
        MvcResult r = register("pending@test.local", "Passw0rdOK")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.user.status").value("PENDING_VERIFICATION"))
                .andReturn();
        assertThat(r.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).noneMatch(h -> h.startsWith("refresh_token="));
        NguoiDung u = userByEmail("pending@test.local").orElseThrow();
        assertThat(u.getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
        assertThat(u.getVerificationToken()).as("chỉ lưu hash token").isNotNull().isNotEqualTo(verificationToken(r));
        assertThat(u.getVerificationExpiresAt()).isBetween(LocalDateTime.now().plusHours(23), LocalDateTime.now().plusHours(25));
        assertThat(emails.sentTo("pending@test.local")).singleElement()
                .satisfies(m -> assertThat(m.body()).contains("/verify-email?token="));
        assertThat(audits(AuditAction.REGISTER)).hasSize(1);
    }

    @Test
    @DisplayName("TC-UC01-04 | BR-BIZ-04 | PENDING_VERIFICATION đăng nhập đúng mật khẩu -> 403 'chưa xác thực email'")
    void pendingCannotLogin() throws Exception {
        register("pending2@test.local", "Passw0rdOK").andExpect(status().isCreated());
        login("pending2@test.local", "Passw0rdOK")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value(containsString("xác thực email")))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test
    @DisplayName("TC-UC01-04 | verify-email token đúng -> 200, ACTIVE, emailVerifiedAt; sau đó đăng nhập được; token dùng lại -> 400")
    void verifyEmailThenLogin() throws Exception {
        String token = verificationToken(register("verify@test.local", "Passw0rdOK").andExpect(status().isCreated()).andReturn());
        mvc.perform(post("/api/auth/verify-email").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON).content(json("token", token)))
                .andExpect(status().isOk());
        NguoiDung u = userByEmail("verify@test.local").orElseThrow();
        assertThat(u.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(u.getEmailVerifiedAt()).isNotNull();
        assertThat(audits(AuditAction.EMAIL_VERIFIED)).hasSize(1);
        login("verify@test.local", "Passw0rdOK").andExpect(status().isOk());
        mvc.perform(post("/api/auth/verify-email").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON).content(json("token", token)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(400, 410));
    }

    @Test
    @DisplayName("TC-UC01-04 | verify-email token sai -> 400")
    void verifyWrongToken400() throws Exception {
        register("wrongtoken@test.local", "Passw0rdOK").andExpect(status().isCreated());
        mvc.perform(post("/api/auth/verify-email").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("token", "khong-dung-token")))
                .andExpect(status().isBadRequest());
        assertThat(userByEmail("wrongtoken@test.local").orElseThrow().getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    }

    @Test
    @DisplayName("TC-UC01-04 | verify-email token hết hạn (> 24h) -> 410 'Link xác thực đã hết hạn'")
    void verifyExpiredToken410() throws Exception {
        String token = verificationToken(register("expired@test.local", "Passw0rdOK").andExpect(status().isCreated()).andReturn());
        userByEmail("expired@test.local").orElseThrow().setVerificationExpiresAt(LocalDateTime.now().minusMinutes(1));
        mvc.perform(post("/api/auth/verify-email").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON).content(json("token", token)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.msg").value(containsString("hết hạn")));
        assertThat(userByEmail("expired@test.local").orElseThrow().getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    }

    @Test
    @DisplayName("TC-UC01-04 | ngoài dev mode: response không có devVerificationLink; resend-verification luôn 200 (chống dò email)")
    void noDevLinkOutsideDevModeAndResend() throws Exception {
        emails.setDevMode(false);
        register("prod@test.local", "Passw0rdOK")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.devVerificationLink").doesNotExist());
        String firstHash = userByEmail("prod@test.local").orElseThrow().getVerificationToken();
        TestUsers.ageVerification(userByEmail("prod@test.local").orElseThrow(), 2);   // wave 3: vượt cooldown resend (W1-m4)

        String msgKnown = read(mvc.perform(post("/api/auth/resend-verification").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "prod@test.local"))).andExpect(status().isOk()).andReturn(), "$.msg");
        String msgUnknown = read(mvc.perform(post("/api/auth/resend-verification").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "khongtontai@test.local"))).andExpect(status().isOk()).andReturn(), "$.msg");
        assertThat(msgUnknown).as("cùng thông báo cho email có/không tồn tại").isEqualTo(msgKnown);
        assertThat(userByEmail("prod@test.local").orElseThrow().getVerificationToken()).isNotEqualTo(firstHash);
    }

    @Test
    @DisplayName("UC01 | DISABLED / ANONYMIZED đăng nhập đúng mật khẩu -> 403")
    void disabledCannotLogin() throws Exception {
        saveUser("disabled@test.local", "RECEPTIONIST", UserStatus.DISABLED);
        saveUser("anon@test.local", "GUEST", UserStatus.ANONYMIZED);
        login("disabled@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isForbidden());
        login("anon@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isForbidden());
    }

    // ================================================================== TC-UC01-02 khóa tài khoản

    @Test
    @DisplayName("TC-UC01-02 | sai email hoặc sai mật khẩu -> cùng 401 'Email hoặc mật khẩu không đúng' (không lộ email tồn tại)")
    void genericLoginError() throws Exception {
        activeUser("known@test.local");
        String m1 = read(login("known@test.local", "SaiMatKhau9").andExpect(status().isUnauthorized()).andReturn(), "$.msg");
        String m2 = read(login("unknown@test.local", "SaiMatKhau9").andExpect(status().isUnauthorized()).andReturn(), "$.msg");
        assertThat(m1).isEqualTo(m2).contains("Email hoặc mật khẩu không đúng");
        assertThat(audits(AuditAction.LOGIN_FAILED)).hasSize(2)
                .allSatisfy(a -> assertThat(String.valueOf(a.getDetail())).doesNotContain("@test.local"));
    }

    @Test
    @DisplayName("TC-UC01-02 | BR-BIZ-02 | sai 5 lần -> khóa 15 phút (lockedUntil), email cảnh báo, audit; đang khóa -> 423 kể cả mật khẩu đúng")
    void fiveFailuresTempLock() throws Exception {
        NguoiDung u = activeUser("lock@test.local");
        for (int i = 1; i <= 4; i++) {
            login("lock@test.local", "SaiMatKhau" + i).andExpect(status().isUnauthorized());
            assertThat(reload(u).getLockedUntil()).as("chưa khóa sau %d lần", i).isNull();
        }
        int fifth = login("lock@test.local", "SaiMatKhau5").andReturn().getResponse().getStatus();
        assertThat(fifth).isIn(401, 423);

        NguoiDung locked = reload(u);
        assertThat(locked.getFailedLoginCount()).isEqualTo(5);
        assertThat(locked.getLockedUntil()).isBetween(LocalDateTime.now().plusMinutes(14), LocalDateTime.now().plusMinutes(16));
        assertThat(locked.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(emails.sentTo("lock@test.local")).as("EF01-B: email cảnh báo").isNotEmpty();
        assertThat(audits(AuditAction.ACCOUNT_TEMP_LOCKED)).hasSize(1);

        login("lock@test.local", TestUsers.DEFAULT_PASSWORD)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value(423))
                .andExpect(jsonPath("$.msg").value(containsString("Thử lại sau")))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test
    @DisplayName("TC-UC01-02 | BR-BIZ-02 | hết 15 phút đăng nhập đúng được và reset bộ đếm")
    void unlockAfterTimeout() throws Exception {
        NguoiDung u = activeUser("timeout@test.local");
        u.setFailedLoginCount(5);
        u.setLockedUntil(LocalDateTime.now().minusSeconds(1));
        login("timeout@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk());
        assertThat(reload(u).getFailedLoginCount()).isZero();
        assertThat(reload(u).getLockedUntil()).isNull();
        assertThat(reload(u).getLastLoginAt()).isNotNull();
        assertThat(audits(AuditAction.LOGIN_SUCCESS)).hasSize(1);
    }

    @Test
    @DisplayName("TC-UC01-02 | BR-BIZ-02 | sai tới lần thứ 10 -> status LOCKED, audit ACCOUNT_LOCKED; đăng nhập đúng -> 423 'liên hệ quản trị viên'")
    void tenFailuresPermanentLock() throws Exception {
        NguoiDung u = activeUser("perm@test.local");
        for (int i = 1; i <= 10; i++) {
            if (reload(u).getLockedUntil() != null) reload(u).setLockedUntil(LocalDateTime.now().minusSeconds(1)); // giả lập đã qua 15'
            login("perm@test.local", "SaiMatKhau" + i).andReturn();
        }
        assertThat(reload(u).getStatus()).isEqualTo(UserStatus.LOCKED);
        assertThat(audits(AuditAction.ACCOUNT_LOCKED)).hasSize(1);
        reload(u).setLockedUntil(null);
        login("perm@test.local", TestUsers.DEFAULT_PASSWORD)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.msg").value(containsString("quản trị viên")));
    }

    @Test
    @DisplayName("TC-UC01-02 | đăng nhập đúng trước khi đủ 5 lần -> reset failedLoginCount=0")
    void successResetsCounter() throws Exception {
        NguoiDung u = activeUser("reset@test.local");
        for (int i = 0; i < 3; i++) login("reset@test.local", "SaiMatKhau9").andExpect(status().isUnauthorized());
        assertThat(reload(u).getFailedLoginCount()).isEqualTo(3);
        login("reset@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk());
        assertThat(reload(u).getFailedLoginCount()).isZero();
    }

    // ================================================================== TC-UC01-03 JWT + refresh cookie

    @Test
    @DisplayName("TC-UC01-03 | BR-BIZ-03 | login: access token sống 15 phút, KHÔNG có refreshToken trong body, cookie HttpOnly/SameSite=Strict/Path=/api/auth/7 ngày")
    void loginTokensAndCookie() throws Exception {
        NguoiDung u = activeUser("jwt@test.local");
        MvcResult r = login("jwt@test.local", TestUsers.DEFAULT_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.email").value("jwt@test.local"))
                .andExpect(jsonPath("$.data.vaiTro", contains("GUEST")))
                .andExpect(jsonPath("$.data.mustChangePassword").value(false))
                .andReturn();
        String jwt = read(r, "$.data.accessToken");
        assertThat(jwtClaim(jwt, "exp") - jwtClaim(jwt, "iat")).as("TTL access token (giây)").isEqualTo(900);

        String cookie = setCookie(r);
        assertThat(cookie).containsIgnoringCase("HttpOnly")
                .containsIgnoringCase("SameSite=Strict")
                .contains("Path=/api/auth")
                .contains("Max-Age=604800");
        String raw = cookieValue(r);
        assertThat(raw).isNotBlank();
        assertThat(db.all(RefreshToken.class)).singleElement().satisfies(t -> {
            assertThat(t.getNguoiDung().getId()).isEqualTo(u.getId());
            assertThat(t.getTokenHash()).as("DB chỉ lưu hash").isNotEqualTo(raw).hasSize(64);
            assertThat(t.getExpiresAt()).isBetween(LocalDateTime.now().plusDays(7).minusMinutes(5), LocalDateTime.now().plusDays(7).plusMinutes(5));
            assertThat(t.getRevokedAt()).isNull();
        });
    }

    @Test
    @DisplayName("TC-UC01-03 | refresh: cookie hợp lệ -> 200 access token mới + cookie mới (rotation), token cũ bị thu hồi")
    void refreshRotates() throws Exception {
        activeUser("rot@test.local");
        String c1 = cookieValue(login("rot@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk()).andReturn());
        MvcResult r2 = refresh(c1).andExpect(status().isOk()).andExpect(jsonPath("$.data.accessToken").isNotEmpty()).andReturn();
        String c2 = cookieValue(r2);
        assertThat(c2).isNotEqualTo(c1);
        assertThat(db.all(RefreshToken.class)).hasSize(2).filteredOn(t -> t.getRevokedAt() == null).hasSize(1);
        refresh(c2).andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-UC01-03 | BR-BIZ-03 | dùng lại refresh token đã rotate -> 401, thu hồi TOÀN BỘ token của user, audit TOKEN_REFRESH_REUSE_DETECTED")
    void refreshReuseRevokesAll() throws Exception {
        activeUser("reuse@test.local");
        String c1 = cookieValue(login("reuse@test.local", TestUsers.DEFAULT_PASSWORD).andReturn());
        String c2 = cookieValue(refresh(c1).andExpect(status().isOk()).andReturn());
        // wave 3: Dev C có grace period (app.security.refresh-reuse-grace-seconds, mặc định 10s) -> giả lập đã qua 11s
        db.all(RefreshToken.class).stream().filter(t -> t.getRevokedAt() != null)
                .forEach(t -> t.setRevokedAt(t.getRevokedAt().minusSeconds(11)));

        refresh(c1).andExpect(status().isUnauthorized());
        assertThat(db.all(RefreshToken.class)).allSatisfy(t -> assertThat(t.getRevokedAt()).isNotNull());
        assertThat(audits(AuditAction.TOKEN_REFRESH_REUSE_DETECTED)).hasSize(1);
        refresh(c2).andExpect(status().isUnauthorized()); // token mới nhất cũng bị thu hồi
    }

    @Test
    @DisplayName("TC-UC01-03 | W1-m2 | dùng lại token vừa rotate TRONG grace period (≤10s, nhiều tab) -> 401 nhưng KHÔNG thu hồi toàn bộ, không audit reuse")
    void refreshReuseWithinGraceDoesNotRevokeAll() throws Exception {
        activeUser("grace@test.local");
        String c1 = cookieValue(login("grace@test.local", TestUsers.DEFAULT_PASSWORD).andReturn());
        String c2 = cookieValue(refresh(c1).andExpect(status().isOk()).andReturn());

        refresh(c1).andExpect(status().isUnauthorized());   // tab thứ 2 gửi cookie cũ ngay sau đó
        assertThat(db.all(RefreshToken.class)).filteredOn(t -> t.getRevokedAt() == null).as("token mới vẫn hiệu lực").hasSize(1);
        assertThat(audits(AuditAction.TOKEN_REFRESH_REUSE_DETECTED)).isEmpty();
        refresh(c2).andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-UC01-03 | refresh thiếu cookie / cookie rác / hết hạn -> 401 và xóa cookie")
    void refreshInvalid401() throws Exception {
        refresh(null).andExpect(status().isUnauthorized());
        MvcResult r = refresh("rac-khong-hop-le").andExpect(status().isUnauthorized()).andReturn();
        assertThat(setCookie(r)).contains("Max-Age=0");

        activeUser("exp@test.local");
        String c = cookieValue(login("exp@test.local", TestUsers.DEFAULT_PASSWORD).andReturn());
        db.all(RefreshToken.class).forEach(t -> t.setExpiresAt(LocalDateTime.now().minusSeconds(1)));
        refresh(c).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("TC-UC01-03 | BR-BIZ-03 | logout: 200, xóa cookie (Max-Age=0), refresh token bị thu hồi, access token bị chặn")
    void logoutRevokes() throws Exception {
        activeUser("logout@test.local");
        MvcResult lr = login("logout@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk()).andReturn();
        String jwt = read(lr, "$.data.accessToken");
        String c = cookieValue(lr);

        mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)).andExpect(status().isOk());

        MvcResult out = mvc.perform(post("/api/auth/logout").with(ip(clientIp))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt).cookie(new Cookie("refresh_token", c)))
                .andExpect(status().isOk()).andReturn();
        assertThat(setCookie(out)).contains("Max-Age=0");
        assertThat(db.all(RefreshToken.class)).allSatisfy(t -> assertThat(t.getRevokedAt()).isNotNull());
        refresh(c).andExpect(status().isUnauthorized());
        assertThat(mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("TC-UC01-03 | logout không có token/cookie vẫn 200")
    void logoutWithoutTokens() throws Exception {
        mvc.perform(post("/api/auth/logout").with(ip(clientIp))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-UC01-03 | access token hết hạn gọi API -> 401 (không phải 403) để FE tự gọi /auth/refresh")
    void expiredAccessToken401() throws Exception {
        NguoiDung u = activeUser("expired-jwt@test.local");
        String secret = wac.getEnvironment().getRequiredProperty("app.jwt.secret");
        long now = System.currentTimeMillis();
        String expired = io.jsonwebtoken.Jwts.builder()
                .subject(u.getEmail()).claim("uid", u.getId()).claim("roles", List.of("ROLE_GUEST"))
                .issuedAt(new java.util.Date(now - 16 * 60_000L))
                .expiration(new java.util.Date(now - 60_000L))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
        mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/user/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("UC01 | token hợp lệ nhưng tài khoản bị DISABLED sau đó -> bị chặn ngay (filter nạp lại user mỗi request)")
    void disabledAfterLoginBlocked() throws Exception {
        NguoiDung u = activeUser("later-disabled@test.local");
        String jwt = read(login("later-disabled@test.local", TestUsers.DEFAULT_PASSWORD).andExpect(status().isOk()).andReturn(),
                "$.data.accessToken");
        reload(u).setStatus(UserStatus.DISABLED);
        assertThat(mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("TC-UC01-03 | staff mustChangePassword=true: login trả mustChangePassword=true")
    void loginReportsMustChangePassword() throws Exception {
        NguoiDung s = saveUser("must@test.local", "RECEPTIONIST");
        s.setMustChangePassword(true);
        login("must@test.local", TestUsers.DEFAULT_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));
    }
}
