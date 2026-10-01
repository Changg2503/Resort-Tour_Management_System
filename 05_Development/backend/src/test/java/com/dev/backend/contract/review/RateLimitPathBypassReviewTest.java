package com.dev.backend.contract.review;

import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.URI;

import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * CONTRACT TEST — Reviewer W1-M1 (Dev C, đang sửa): RateLimitFilter so path bằng getRequestURI() thô nên
 * /api/auth/%6Cogin né giới hạn 100 req/phút/IP (BR-TECH-01, TC-UC01-08) mà vẫn vào handler /login.
 * <p>
 * Yêu cầu: mọi biến thể path tới endpoint auth (mã hóa URL, //, dấu / cuối, chữ hoa) hoặc bị TÍNH CHUNG vào bộ đếm
 * của IP, hoặc bị từ chối trước handler (firewall/404). Không được "lọt" tới handler sau khi IP đã dùng hết 100 lượt.
 * "Lọt tới handler" nhận biết qua body: gửi {} -> handler trả lỗi validation có trường "errors".
 * Trạng thái: ĐỎ tới khi Dev C chuẩn hóa path (ít nhất biến thể %6Cogin đã được Reviewer kiểm chứng là lọt).
 */
@Tag("contract")
class RateLimitPathBypassReviewTest extends AbstractApiTest {

    @BeforeEach
    void awayFromMinuteBoundary() throws InterruptedException {
        long inMinute = System.currentTimeMillis() % 60_000L;
        if (inMinute > 50_000L) Thread.sleep(60_000L - inMinute + 200L);
    }

    private MockHttpServletResponse send(String rawPath, String clientIp) throws Exception {
        return mvc.perform(post(new URI(rawPath)).with(ip(clientIp)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse();
    }

    /** true nếu request tới được controller /api/auth/login (lỗi validation của @Valid LoginRequest). */
    private static boolean reachedLoginHandler(MockHttpServletResponse r) throws Exception {
        return r.getStatus() == 400 && r.getContentAsString().contains("\"errors\"");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/api/auth/%6Cogin", "/api/auth/%6c%6f%67%69%6e", "/api/auth//login", "/api/auth/login/", "/api/auth/LOGIN"})
    @DisplayName("W1-M1 | BR-TECH-01 | IP đã dùng hết 100 lượt: biến thể path của /login KHÔNG được lọt tới handler")
    void variantAfterLimitIsBlocked(String variant) throws Exception {
        String attacker = TestUsers.randomIp();
        for (int i = 0; i < 100; i++) send("/api/auth/login", attacker);
        assertThat(send("/api/auth/login", attacker).getStatus()).as("đường chuẩn đã bị chặn").isEqualTo(429);

        MockHttpServletResponse r = send(variant, attacker);
        assertThat(reachedLoginHandler(r)).as("%s lọt tới handler login (status %d) — né rate limit", variant, r.getStatus()).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/api/auth/%6Cogin", "/api/auth/login/"})
    @DisplayName("W1-M1 | chỉ dùng biến thể path: request thứ 101 cũng bị chặn (429) hoặc không tới handler")
    void variantOnlyIsCounted(String variant) throws Exception {
        String attacker = TestUsers.randomIp();
        MockHttpServletResponse last = null;
        for (int i = 0; i < 101; i++) last = send(variant, attacker);
        assertThat(reachedLoginHandler(last)).as("request thứ 101 qua %s vẫn tới handler", variant).isFalse();
    }
}
