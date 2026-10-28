package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.OpenClosedStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolioResponse {
    private String id;
    private String folioNumber;
    private String datPhongId;
    private String bookingCode;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String roomNumber;
    private String hangPhongName;
    private String hangPhongCode;
    private OpenClosedStatus status;
    private LocalDateTime openedAt;
    private LocalDateTime closedAt;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private BigDecimal balance;
    private List<FolioTransactionResponse> transactions;
}
