package com.dev.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** PAY-10: khách không có tài khoản tra cứu đơn bằng mã đơn + email đã đặt. */
public record TraCuuDonRequest(
        @NotBlank(message = "Mã đơn là bắt buộc") @Size(max = 30) String bookingCode,
        @NotBlank(message = "Email là bắt buộc") @Email(message = "Email không hợp lệ") String email) {
}
