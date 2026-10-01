package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.ConsentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** UC02 — trạng thái đồng ý xử lý dữ liệu (BR-LEGAL-02). */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentResponse {
    private ConsentType consentType;
    private Boolean granted;
    private String policyVersion;
    private LocalDateTime grantedAt;
    private LocalDateTime revokedAt;
}
