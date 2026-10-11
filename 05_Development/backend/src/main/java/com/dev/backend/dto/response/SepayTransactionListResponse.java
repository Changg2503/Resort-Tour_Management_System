package com.dev.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response của SePay API GET /userapi/transactions/list (dùng khi chạy localhost, không có webhook).
 * Số tiền SePay trả dạng chuỗi ("2277000.00") nên giữ String và tự parse.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SepayTransactionListResponse(Integer status, List<Transaction> transactions) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Transaction(
            String id,
            @JsonProperty("transaction_content") String transactionContent,
            @JsonProperty("amount_in") String amountIn,
            String code) {
    }
}
