package com.dev.backend.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** Xác thực webhook SePay: endpoint public nên header Apikey là lớp bảo vệ duy nhất. */
class SepayPropertiesTest {

    @Test
    @DisplayName("Đúng header \"Apikey {key}\": hợp lệ, chấp nhận khoảng trắng đầu/cuối")
    void dungKey_hopLe() {
        SepayProperties props = propsWithKey("secret-key");

        assertThat(props.isValidWebhookAuthorization("Apikey secret-key")).isTrue();
        assertThat(props.isValidWebhookAuthorization("  Apikey secret-key ")).isTrue();
    }

    @Test
    @DisplayName("Sai key, sai tiền tố, thiếu header: từ chối")
    void saiKey_tuChoi() {
        SepayProperties props = propsWithKey("secret-key");

        assertThat(props.isValidWebhookAuthorization("Apikey wrong")).isFalse();
        assertThat(props.isValidWebhookAuthorization("Bearer secret-key")).isFalse();
        assertThat(props.isValidWebhookAuthorization("secret-key")).isFalse();
        assertThat(props.isValidWebhookAuthorization(null)).isFalse();
    }

    @Test
    @DisplayName("Chưa cấu hình key: từ chối MỌI request, kể cả header rỗng khớp key rỗng")
    void chuaCauHinhKey_tuChoiTatCa() {
        assertThat(propsWithKey("").isValidWebhookAuthorization("Apikey ")).isFalse();
        assertThat(propsWithKey(null).isValidWebhookAuthorization("Apikey null")).isFalse();
    }

    @Test
    @DisplayName("Chế độ demo chỉ bật khi test-amount > 0")
    void cheDoDemo() {
        SepayProperties props = new SepayProperties();

        assertThat(props.isTestMode()).isFalse();
        ReflectionTestUtils.setField(props, "testAmount", 2000L);
        assertThat(props.isTestMode()).isTrue();
    }

    @Test
    @DisplayName("SePay API chỉ được gọi khi có đủ token và số tài khoản")
    void apiCauHinhDayDu() {
        SepayProperties props = new SepayProperties();
        assertThat(props.isApiConfigured()).isFalse();

        ReflectionTestUtils.setField(props, "apiToken", "token");
        assertThat(props.isApiConfigured()).isFalse();

        ReflectionTestUtils.setField(props, "accountNumber", "0123456789");
        assertThat(props.isApiConfigured()).isTrue();
    }

    private SepayProperties propsWithKey(String key) {
        SepayProperties props = new SepayProperties();
        ReflectionTestUtils.setField(props, "webhookApiKey", key);
        return props;
    }
}
