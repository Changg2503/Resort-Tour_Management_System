package com.dev.backend.devC;

import com.dev.backend.config.SecurityConfig;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.JwtTokenProvider;
import com.dev.backend.security.RateLimitFilter;
import com.dev.backend.security.RefreshCookieHelper;
import com.dev.backend.constant.enums.UserStatus;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Dev C — BR-TECH-01 (rate limit), BR-BIZ-01 (BCrypt 12), BR-BIZ-03 (cookie, typ=access). */
class RateLimitAndSecurityDevCTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef-devC-test";

    private RateLimitFilter filter;
    private MutableClock clock;

    @BeforeEach
    void setUp() {
        filter = new RateLimitFilter(100);
        // đầu một phút để cả 101 request nằm trong cùng cửa sổ
        clock = new MutableClock(Instant.parse("2026-09-24T03:00:00Z"));
        filter.setClock(clock);
    }

    private MockHttpServletResponse call(String ip, String method, String uri) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res;
    }

    @Test
    void over100RequestsPerMinutePerIp_returns429WithRetryAfter() throws Exception {
        String[] paths = {"/api/auth/login", "/api/auth/register", "/api/auth/refresh",
                "/api/auth/verify-email", "/api/auth/resend-verification"};
        for (int i = 0; i < 100; i++) {
            // tính chung mọi endpoint auth của 1 IP
            assertThat(call("10.0.0.1", "POST", paths[i % paths.length]).getStatus()).as("request %d", i + 1).isEqualTo(200);
        }
        MockHttpServletResponse blocked = call("10.0.0.1", "POST", "/api/auth/login");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(Integer.parseInt(blocked.getHeader("Retry-After"))).isBetween(1, 60);
        assertThat(blocked.getContentAsString(StandardCharsets.UTF_8))
                .contains("\"code\":429").contains("Quá nhiều yêu cầu, vui lòng thử lại sau");

        // IP khác không bị ảnh hưởng; endpoint không thuộc auth không bị giới hạn; preflight không tính
        assertThat(call("10.0.0.2", "POST", "/api/auth/login").getStatus()).isEqualTo(200);
        assertThat(call("10.0.0.1", "GET", "/api/hang-phong/1").getStatus()).isEqualTo(200);
        assertThat(call("10.0.0.1", "OPTIONS", "/api/auth/login").getStatus()).isEqualTo(200);
    }

    @Test
    void encodedOrNonCanonicalPaths_cannotBypassLimit() throws Exception {
        // W1-M1: mọi biến thể đều tính chung vào giới hạn của IP
        String[] variants = {"/api/auth/%6Cogin", "/api/auth/login/", "/api/auth//login", "/api/auth/login;jsessionid=abc",
                "/api/auth/./login", "/API/AUTH/LOGIN", "/api/auth/%72efresh", "/api/auth/khong-ton-tai"};
        for (int i = 0; i < 100; i++) {
            assertThat(call("10.0.1.1", "POST", variants[i % variants.length]).getStatus()).isEqualTo(200);
        }
        for (String v : variants) {
            assertThat(call("10.0.1.1", "POST", v).getStatus()).as(v).isEqualTo(429);
        }
        // logout và API ngoài /api/auth không bị giới hạn
        assertThat(call("10.0.1.1", "POST", "/api/auth/logout").getStatus()).isEqualTo(200);
        assertThat(call("10.0.1.1", "POST", "/api/auth/%6Cogout").getStatus()).isEqualTo(200);
        assertThat(call("10.0.1.1", "POST", "/api/dat-phong").getStatus()).isEqualTo(200);
    }

    @Test
    void trackedIpsAreCapped_newIpsShareOverflowBucket_purgedByJob() throws Exception {
        // W1-m5: trần cứng, không quét map trong đường xử lý request
        RateLimitFilter small = new RateLimitFilter(3, 10);
        small.setClock(clock);
        for (int i = 0; i < 10; i++) small.tryAcquire("10.1.0." + i);
        assertThat(small.trackedIps()).isEqualTo(10);
        for (int i = 0; i < 3; i++) assertThat(small.tryAcquire("10.2.0." + i)).isZero();   // dùng chung bộ đếm tràn
        assertThat(small.tryAcquire("10.2.0.99")).isPositive();
        assertThat(small.trackedIps()).isEqualTo(11);                                        // 10 IP + 1 bộ đếm tràn
        clock.advance(Duration.ofMinutes(3));
        small.purgeStale();
        assertThat(small.trackedIps()).isZero();
    }

    @Test
    void ipv6GroupedBy64Prefix() throws Exception {
        for (int i = 0; i < 100; i++) {
            assertThat(call("2001:db8:1:2::" + Integer.toHexString(i + 1), "POST", "/api/auth/login").getStatus()).isEqualTo(200);
        }
        assertThat(call("2001:db8:1:2:ffff::1", "POST", "/api/auth/login").getStatus()).isEqualTo(429);
        assertThat(call("2001:db8:1:3::1", "POST", "/api/auth/login").getStatus()).isEqualTo(200);   // /64 khác
        assertThat(call("không-phải-ip", "POST", "/api/auth/login").getStatus()).isEqualTo(200);
    }

    @Test
    void corsWildcard_disablesCredentialsInDev_andFailsInProd() {
        SecurityConfig dev = new SecurityConfig(null, null, null);
        ReflectionTestUtils.setField(dev, "allowedOrigins", "*");
        CorsConfiguration c = ((UrlBasedCorsConfigurationSource) dev.corsConfigurationSource()).getCorsConfigurations().get("/**");
        assertThat(c.getAllowCredentials()).isFalse();

        ReflectionTestUtils.setField(dev, "allowedOrigins", "http://localhost:5173, http://127.0.0.1:5173");
        c = ((UrlBasedCorsConfigurationSource) dev.corsConfigurationSource()).getCorsConfigurations().get("/**");
        assertThat(c.getAllowCredentials()).isTrue();
        assertThat(c.getAllowedOrigins()).containsExactly("http://localhost:5173", "http://127.0.0.1:5173");
        assertThat(c.checkOrigin("http://localhost:3000")).isNull();

        SecurityConfig prod = new SecurityConfig(null, null, null);
        ReflectionTestUtils.setField(prod, "allowedOrigins", "*");
        ReflectionTestUtils.setField(prod, "requireHttps", true);
        assertThatThrownBy(prod::corsConfigurationSource).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void slidingWindow_allowsAgainAfterWindowPasses() throws Exception {
        for (int i = 0; i < 100; i++) call("10.0.0.3", "POST", "/api/auth/login");
        assertThat(call("10.0.0.3", "POST", "/api/auth/login").getStatus()).isEqualTo(429);
        // nửa phút sau sang cửa sổ mới vẫn còn ước lượng ~50 từ cửa sổ trước -> được thêm khoảng 49
        clock.advance(Duration.ofSeconds(90));
        int allowed = 0;
        for (int i = 0; i < 100; i++) if (call("10.0.0.3", "POST", "/api/auth/login").getStatus() == 200) allowed++;
        assertThat(allowed).isBetween(45, 55);
        clock.advance(Duration.ofMinutes(2));
        assertThat(call("10.0.0.3", "POST", "/api/auth/login").getStatus()).isEqualTo(200);
    }

    @Test
    void bcryptStrengthIs12() {
        PasswordEncoder encoder = new SecurityConfig(null, null, null).passwordEncoder();
        String hash = encoder.encode("Abcdef12");
        assertThat(hash).startsWith("$2a$12$");
        assertThat(encoder.matches("Abcdef12", hash)).isTrue();
    }

    @Test
    void refreshCookie_isHttpOnlyStrictScopedAnd7Days() {
        RefreshCookieHelper helper = new RefreshCookieHelper("refresh_token", "/api/auth", true, "Strict", 604_800_000L);
        String cookie = helper.build("abc").toString();
        assertThat(cookie).contains("refresh_token=abc").contains("HttpOnly").contains("SameSite=Strict")
                .contains("Path=/api/auth").contains("Max-Age=604800").contains("Secure");
        ResponseCookie cleared = helper.clear();
        assertThat(cleared.getMaxAge()).isEqualTo(Duration.ZERO);
        assertThat(cleared.toString()).contains("Max-Age=0");
    }

    @Test
    void accessTokenHasTypAccess_refreshJwtRejectedAsAccess() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, 900_000, 604_800_000);
        CustomUserDetails u = new CustomUserDetails("user-1", "a@example.com", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_GUEST")), false);
        String access = provider.generateAccessToken(u);
        assertThat(provider.validateAccessToken(access)).isTrue();
        assertThat(provider.getAccessTokenValiditySeconds()).isEqualTo(900);
        assertThat(provider.getExpirationFromJWT(access).getTime() - System.currentTimeMillis())
                .isBetween(890_000L, 900_000L);   // BR-BIZ-03: 15 phút

        // refresh JWT kiểu cũ (typ=refresh) cùng khóa ký -> không được dùng làm access token
        String legacyRefresh = Jwts.builder().subject("a@example.com").claim("uid", "user-1").claim("typ", "refresh")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
        assertThat(provider.validateToken(legacyRefresh)).isTrue();
        assertThat(provider.validateAccessToken(legacyRefresh)).isFalse();
        assertThat(provider.validateAccessToken("khong-phai-jwt")).isFalse();
    }
}
