package com.dev.backend.dto.request;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body SePay gửi tới POST /api/webhooks/sepay khi tài khoản có biến động số dư. */
@Getter
@Setter
@NoArgsConstructor
public class SepayWebhookPayload {
    /** ID giao dịch phía SePay — dùng chống xử lý trùng khi SePay gọi lại. */
    private Long id;
    private String gateway;
    private String transactionDate;
    private String accountNumber;
    /** Mã thanh toán SePay tự tách theo "Cấu trúc mã thanh toán" (có thể null). */
    private String code;
    private String content;
    /** "in" = tiền vào, "out" = tiền ra. */
    private String transferType;
    private Long transferAmount;
    private Long accumulated;
    private String subAccount;
    private String referenceCode;
    private String description;
}
