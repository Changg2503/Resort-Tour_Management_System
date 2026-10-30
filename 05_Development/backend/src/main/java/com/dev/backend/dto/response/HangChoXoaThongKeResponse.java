package com.dev.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Số liệu đầu màn "Hàng chờ xóa dữ liệu". */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HangChoXoaThongKeResponse {
    private long scheduled;
    /** SCHEDULED có hạn trong 24 giờ tới. */
    private long dueWithin24h;
    /** SCHEDULED mà khách đã yêu cầu xóa ngay — chờ ADMIN xử lý. */
    private long purgeRequested;
    private long onHold;
    private long purged;
    /** Thời hạn lưu trữ đang cấu hình (giờ). */
    private int purgeAfterHours;
}
