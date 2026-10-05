package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FolioTransactionResponse {
    private String id;
    private String soKhachId;
    private TransactionType transactionType;
    private Direction direction;
    private BigDecimal amount;
    private BigDecimal signedAmount;
    private String description;
    private SourceRefType sourceRefType;
    private String sourceRefId;
    private LocalDate businessDate;
    private LocalDateTime postedAt;
    private String postedBy;
}
