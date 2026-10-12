package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HoaDonPhienBanKotResponse {
    private String id;
    private String orderCode;
    private OrderStatus status;
    private LocalDateTime orderedAt;
    private BigDecimal totalAmount;
    private String note;
    private List<DonMonItemResponse> items;
}
