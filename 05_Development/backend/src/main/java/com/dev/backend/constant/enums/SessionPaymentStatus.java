package com.dev.backend.constant.enums;

/** Trạng thái thanh toán của hóa đơn phiên bàn (tính từ thanh_toan FNB_DIRECT + giao dịch folio, không lưu cột riêng). */
public enum SessionPaymentStatus {
    UNPAID, PENDING_TRANSFER, PAID, CHARGED_TO_ROOM
}
