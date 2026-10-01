package com.dev.backend.contract.uc01;

import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev C: security/RateLimitFilter (BR-TECH-01, TC-UC01-08).
 * 100 request/phút/IP (app.security.rate-limit.auth-requests-per-minute), tính CHUNG các endpoint
 * /api/auth/login|register|resend-verification|verify-email|refresh -> request thứ 101 trả 429 + Retry-After.
 * Filter có thể nằm trong SecurityFilterChain hoặc là @Component Filter — AbstractApiTest tự thêm Filter bean ngoài chuỗi.
 * Trạng thái: chờ merge code Dev C.
 */
@Tag("contract")
class RateLimitContractTest extends AbstractApiTest {

    /**
     * Body rỗng -> lỗi validation 400 ngay (không tốn BCrypt) nhưng RateLimitFilter vẫn đếm; nhờ vậy 101 request
     * nằm gọn trong 1 cửa sổ phút. (Đăng nhập sai thật tốn ~250ms/lần do BCrypt 12 -> 100 lần ~25s, có thể vắt qua
     * ranh giới phút và thuật toán sliding-window-counter cho phép thêm vài request — hành vi xấp xỉ chấp nhận được.)
     */
    private int loginStatus(String clientIp) throws Exception {
        return mvc.perform(post("/api/auth/login").with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn().getResponse().getStatus();
    }

    /** Tránh chạy sát cuối một phút (cửa sổ đếm theo phút epoch) để kết quả ổn định. */
    @org.junit.jupiter.api.BeforeEach
    void awayFromMinuteBoundary() throws InterruptedException {
        long inMinute = System.currentTimeMillis() % 60_000L;
        if (inMinute > 50_000L) Thread.sleep(60_000L - inMinute + 200L);
    }

    @Test
    @DisplayName("TC-UC01-08 | BR-TECH-01 | 100 request/phút/IP vào /api/auth/login được xử lý, request thứ 101 -> 429 + Retry-After")
    void login101stIs429() throws Exception {
        String attacker = TestUsers.randomIp();
        for (int i = 1; i <= 100; i++) {
            assertThat(loginStatus(attacker)).as("request thứ %d", i).isNotEqualTo(429);
        }
        MvcResult r = mvc.perform(post("/api/auth/login").with(ip(attacker)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(429))
                .andExpect(jsonPath("$.msg").value("Quá nhiều yêu cầu, vui lòng thử lại sau"))
                .andExpect(header().exists("Retry-After"))
                .andReturn();
        assertThat(Integer.parseInt(r.getResponse().getHeader("Retry-After"))).isBetween(1, 60);

        assertThat(loginStatus(TestUsers.randomIp())).as("IP khác không bị ảnh hưởng").isNotEqualTo(429);
    }

    @Test
    @DisplayName("TC-UC01-08 | giới hạn tính chung mọi endpoint auth của 1 IP (login + register + refresh)")
    void limitSharedAcrossAuthEndpoints() throws Exception {
        String attacker = TestUsers.randomIp();
        for (int i = 0; i < 40; i++) {
            loginStatus(attacker);
            mvc.perform(post("/api/auth/register").with(ip(attacker)).contentType(MediaType.APPLICATION_JSON).content("{}"));
        }
        for (int i = 0; i < 20; i++) {
            assertThat(mvc.perform(post("/api/auth/refresh").with(ip(attacker))).andReturn().getResponse().getStatus()).isNotEqualTo(429);
        }
        assertThat(mvc.perform(post("/api/auth/verify-email").with(ip(attacker)).contentType(MediaType.APPLICATION_JSON)
                .content(json("token", "x"))).andReturn().getResponse().getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("TC-UC01-08 | API không thuộc /api/auth không bị giới hạn bởi RateLimitFilter đăng nhập")
    void nonAuthEndpointNotLimited() throws Exception {
        String clientIp = TestUsers.randomIp();
        for (int i = 0; i < 105; i++) {
            int s = mvc.perform(post("/api/user/me/change-password").with(ip(clientIp))).andReturn().getResponse().getStatus();
            assertThat(s).isNotEqualTo(429);
        }
    }
}
