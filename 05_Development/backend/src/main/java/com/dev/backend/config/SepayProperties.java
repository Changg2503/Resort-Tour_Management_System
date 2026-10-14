package com.dev.backend.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Cấu hình SePay (VietQR + webhook) — giá trị lấy từ backend/.env. */
@Getter
@Component
public class SepayProperties {

    @Value("${app.payment.sepay.webhook-api-key:}")
    private String webhookApiKey;

    @Value("${app.payment.sepay.api-token:}")
    private String apiToken;

    @Value("${app.payment.sepay.bank-code:}")
    private String bankCode;

    @Value("${app.payment.sepay.account-number:}")
    private String accountNumber;

    @Value("${app.payment.sepay.account-holder:}")
    private String accountHolder;

    @Value("${app.payment.sepay.payment-code-prefix:PN}")
    private String paymentCodePrefix;

    @Value("${app.payment.sepay.api-base-url:https://my.sepay.vn}")
    private String apiBaseUrl;

    /**
     * CHỈ DÙNG KHI DEMO: > 0 thì mọi yêu cầu thanh toán chỉ thu đúng số tiền này (vd 2000) để test chuyển khoản thật
     * mà không phải trả cả triệu đồng. Đơn vẫn được ghi nhận là đã trả đủ 100%. Production phải để 0.
     */
    @Value("${app.payment.sepay.test-amount:0}")
    private long testAmount;

    public boolean isTestMode() {
        return testAmount > 0;
    }

    /**
     * CHỈ DÙNG KHI DEV/TEST (tạm thời): true thì "Tôi đã chuyển khoản" / polling kiểm tra coi như đã nhận đủ tiền,
     * không gọi SePay API. Chỉ khai báo trong application-dev.yml nên profile prod luôn là false.
     */
    @Value("${app.payment.mock-success:false}")
    private boolean mockSuccess;

    /** PAY-03: số phút giữ chỗ chờ thanh toán. */
    @Value("${app.payment.hold-minutes:8}")
    private int holdMinutes;

    /**
     * SePay gửi header "Authorization: Apikey {key}". So sánh hằng thời gian (chống timing attack);
     * chưa cấu hình key thì từ chối mọi request.
     */
    public boolean isValidWebhookAuthorization(String authorizationHeader) {
        if (webhookApiKey == null || webhookApiKey.isBlank() || authorizationHeader == null) {
            return false;
        }
        byte[] expected = ("Apikey " + webhookApiKey).getBytes(StandardCharsets.UTF_8);
        byte[] actual = authorizationHeader.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }

    public boolean isApiConfigured() {
        return apiToken != null && !apiToken.isBlank() && accountNumber != null && !accountNumber.isBlank();
    }
}
