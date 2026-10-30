package com.dev.backend.constant.enums;

public enum PaymentStatus {
    // CANCELLED: phiên QR bị bỏ vì đơn đã thu tiền tại quầy (PAY-07)
    INITIATED, SUCCEEDED, FAILED, REFUNDED, CANCELLED
}
