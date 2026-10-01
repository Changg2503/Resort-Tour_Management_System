package com.dev.backend.contract.uc01;

import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Properties;

import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * CONTRACT TEST — Dev C: HTTPS / TLS 1.3 (BR-LEGAL-07, TC-UC01-07, TC-UC02-05).
 * Phần tự động: nội dung application-prod.yml + hành vi SecurityConfig khi app.security.require-https=true
 * (HSTS trên request HTTPS, chuyển hướng HTTP -> HTTPS, cookie refresh có Secure).
 * Phần THỦ CÔNG (không tự động được): handshake TLS 1.3 thật, từ chối TLS 1.2 — xem TEST_REPORT KT-UC01-07.
 * Trạng thái: chờ merge code Dev C.
 */
@Tag("contract")
@TestPropertySource(properties = {
        "app.security.require-https=true",
        "app.security.refresh-cookie.secure=true"
})
class HttpsProdConfigContractTest extends AbstractApiTest {

    static Properties prodYml() {
        ClassPathResource res = new ClassPathResource("application-prod.yml");
        assertThat(res.exists()).as("src/main/resources/application-prod.yml phải tồn tại").isTrue();
        YamlPropertiesFactoryBean f = new YamlPropertiesFactoryBean();
        f.setResources(res);
        return f.getObject();
    }

    static String anyKey(Properties p, String key) {
        StringBuilder sb = new StringBuilder();
        p.forEach((k, v) -> {
            if (k.toString().equals(key) || k.toString().startsWith(key + "[")) sb.append(v).append(',');
        });
        return sb.toString();
    }

    @Test
    @DisplayName("TC-UC01-07 | BR-LEGAL-07 | application-prod.yml: require-https=true, TLSv1.3, SSL bật, cookie Secure, không commit mật khẩu keystore")
    void prodProfileConfig() {
        Properties p = prodYml();
        assertThat(anyKey(p, "app.security.require-https")).contains("true");
        assertThat(anyKey(p, "server.ssl.enabled-protocols")).contains("TLSv1.3").doesNotContain("TLSv1.2").doesNotContain("TLSv1.1");
        assertThat(anyKey(p, "app.security.refresh-cookie.secure")).contains("true");
        assertThat(anyKey(p, "server.ssl.key-store") + anyKey(p, "server.ssl.enabled") + anyKey(p, "server.ssl.bundle"))
                .as("server.ssl được cấu hình").isNotEmpty();
        String pw = anyKey(p, "server.ssl.key-store-password");
        assertThat(pw.isEmpty() || pw.contains("${")).as("mật khẩu keystore lấy từ biến môi trường").isTrue();
    }

    @Test
    @DisplayName("TC-UC01-07 | require-https=true: request HTTPS có header Strict-Transport-Security")
    void hstsOnHttps() throws Exception {
        mvc.perform(post("https://localhost/api/auth/logout").with(ip(TestUsers.randomIp())))
                .andExpect(header().exists("Strict-Transport-Security"));
    }

    @Test
    @DisplayName("TC-UC01-07 | require-https=true: request HTTP bị chuyển hướng sang https:// (không phục vụ qua HTTP thường)")
    void httpRedirectedToHttps() throws Exception {
        MvcResult r = mvc.perform(post("http://localhost/api/auth/login").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "a@test.local", "password", "Passw0rdOK"))).andReturn();
        assertThat(r.getResponse().getStatus()).isBetween(300, 399);
        assertThat(r.getResponse().getHeader(HttpHeaders.LOCATION)).startsWith("https://");
    }

    @Test
    @DisplayName("TC-UC01-07 | refresh-cookie.secure=true: cookie refresh_token có cờ Secure")
    void refreshCookieSecure() throws Exception {
        saveUser("secure@test.local", "GUEST");
        MvcResult r = mvc.perform(post("https://localhost/api/auth/login").with(ip(TestUsers.randomIp()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "secure@test.local", "password", TestUsers.DEFAULT_PASSWORD)))
                .andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(h -> assertThat(h).startsWith("refresh_token=").containsIgnoringCase("Secure"));
    }
}
