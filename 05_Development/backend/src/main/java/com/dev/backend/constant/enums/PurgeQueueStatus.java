package com.dev.backend.constant.enums;

/** SCHEDULED = đang đếm ngược tới due_at; ON_HOLD = tạm hoãn (khiếu nại, tra soát); PURGED = đã xóa. */
public enum PurgeQueueStatus {
    SCHEDULED, ON_HOLD, PURGED
}
