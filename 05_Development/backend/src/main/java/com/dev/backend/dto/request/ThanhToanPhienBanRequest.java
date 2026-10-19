package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThanhToanPhienBanRequest {
    /** CASH / CARD ghi nhận ngay; BANK_TRANSFER tạo mã VietQR SePay chờ khách chuyển khoản. */
    @NotNull(message = "Phương thức thanh toán không được để trống")
    private PaymentMethod method;
}
