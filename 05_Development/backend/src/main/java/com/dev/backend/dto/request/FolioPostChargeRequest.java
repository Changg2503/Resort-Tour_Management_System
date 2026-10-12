package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolioPostChargeRequest {
    @NotNull(message = "Loại giao dịch không được để trống")
    private TransactionType transactionType;

    @NotNull(message = "Chiều giao dịch (DEBIT/CREDIT) không được để trống")
    private Direction direction;

    @NotNull(message = "Số tiền không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền phải lớn hơn 0")
    private BigDecimal amount;

    @NotBlank(message = "Mô tả chi tiết không được để trống")
    private String description;
}
