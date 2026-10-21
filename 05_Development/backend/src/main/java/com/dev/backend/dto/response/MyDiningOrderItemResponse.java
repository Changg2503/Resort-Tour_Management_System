package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
public class MyDiningOrderItemResponse {
    String monAnName;
    Integer quantity;
    BigDecimal unitPrice;
    BigDecimal lineTotal;
    String note;
}
