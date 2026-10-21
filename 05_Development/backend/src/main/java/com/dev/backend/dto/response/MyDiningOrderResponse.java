package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** @trace UC11 - KOT thuộc tài khoản hiện tại, không trả UUID nội bộ hoặc dữ liệu folio. */
@Value
@Builder
public class MyDiningOrderResponse {
    String orderCode;
    OrderType orderType;
    OrderStatus status;
    BigDecimal totalAmount;
    String note;
    LocalDateTime orderedAt;
    String roomNumber;
    String tableNumber;
    List<MyDiningOrderItemResponse> items;
}
