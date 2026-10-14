package com.dev.backend.controller;

import com.dev.backend.config.SepayProperties;
import com.dev.backend.dto.request.SepayWebhookPayload;
import com.dev.backend.service.ThanhToanService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * SePay gọi khi tài khoản nhận tiền có giao dịch. Endpoint public (không JWT) nên xác thực bằng
 * header "Authorization: Apikey {SEPAY_WEBHOOK_API_KEY}".
 */
@Slf4j
@RestController
@RequestMapping("/api/webhooks/sepay")
@RequiredArgsConstructor
public class SepayWebhookController {

    private final SepayProperties sepayProperties;
    private final ThanhToanService thanhToanService;
    private final ObjectMapper objectMapper;

    @PostMapping
    @Operation(summary = "Webhook SePay (có tiền vào)")
    public ResponseEntity<Map<String, Object>> receive(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody String rawBody) {
        if (!sepayProperties.isValidWebhookAuthorization(authorization)) {
            log.warn("SePay webhook bị từ chối: sai hoặc thiếu API key");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        SepayWebhookPayload payload;
        try {
            payload = objectMapper.readValue(rawBody, SepayWebhookPayload.class);
        } catch (JacksonException e) {
            log.warn("SePay webhook body không hợp lệ: {}", e.getOriginalMessage());
            return ResponseEntity.badRequest().body(Map.of("success", false));
        }
        // Lưu nguyên văn rawBody vào thanh_toan.gateway_response để đối soát
        thanhToanService.xuLyWebhook(payload, rawBody);
        // SePay cần HTTP 2xx + {"success": true}; giao dịch không khớp đơn nào vẫn trả 200 để SePay không gọi lại mãi
        return ResponseEntity.ok(Map.of("success", true));
    }
}
