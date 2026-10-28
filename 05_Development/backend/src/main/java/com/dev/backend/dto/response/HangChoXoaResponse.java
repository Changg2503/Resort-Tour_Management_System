package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.PurgeQueueStatus;
import com.dev.backend.constant.enums.PurgeTargetType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Một dòng trong màn "Hàng chờ xóa dữ liệu". Không trả họ tên / SĐT / email của khách. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HangChoXoaResponse {
    private String id;
    private PurgeTargetType targetType;
    private String targetId;
    /** Mã đơn (BK-… / TOUR-…); null nếu đơn đã bị xóa khỏi hệ thống. */
    private String bookingCode;
    private String triggerStatus;
    private LocalDateTime enqueuedAt;
    private LocalDateTime dueAt;
    private PurgeQueueStatus status;
    private String holdReason;
    private String heldByName;
    private LocalDateTime heldAt;
    private LocalDateTime purgedAt;
    /** null = job tự động. */
    private String purgedByName;
    /** Lễ tân đánh dấu khách yêu cầu xóa ngay (chờ ADMIN). */
    private LocalDateTime purgeRequestedAt;
    private String purgeRequestedByName;
    /** Cách đã xác minh khách. */
    private String purgeRequestNote;
    private Integer attempts;
    private String lastError;
}
