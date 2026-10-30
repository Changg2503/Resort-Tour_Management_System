package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.constant.enums.DataRequestType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class YeuCauDuLieuResponse {
    private String id;
    private String nguoiDungId;
    private String nguoiDungEmail;
    private String nguoiDungHoTen;
    private DataRequestType requestType;
    private DataRequestStatus status;
    private String reason;
    private LocalDateTime requestedAt;
    /** Thời điểm Admin duyệt. */
    private LocalDateTime approvedAt;
    /** BR-LEGAL-03: hạn thực thi = approvedAt + 72h. */
    private LocalDateTime dueAt;
    /** EF05-B: thời điểm hệ thống cảnh báo vì quá 72h chưa duyệt. */
    private LocalDateTime escalatedAt;
    private String rejectReason;
    private LocalDateTime processedAt;
    private String processedByEmail;
    /** Họ tên Admin đã duyệt / từ chối. */
    private String processedByName;
    /** EF05-B: đang RECEIVED quá 72h. */
    private boolean overdue;
}
