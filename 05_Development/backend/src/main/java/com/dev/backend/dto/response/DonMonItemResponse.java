package com.dev.backend.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DonMonItemResponse {
    String id;
    String monAnId;
    String monAnName;
    Integer quantity;
    BigDecimal unitPrice;
    BigDecimal lineTotal;
    String note;
}
