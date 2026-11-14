package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DonMonResponse {
    String id;
    String orderCode;
    OrderType orderType;
    OrderStatus status;
    Boolean chargeToRoom;
    Boolean folioCharged;
    BigDecimal totalAmount;
    String note;
    LocalDateTime orderedAt;
    String datPhongId;
    String bookingCode;
    String roomNumber;
    String roomContactName;
    String roomContactPhoneMasked;
    LocalDate roomCheckOutDate;
    String banAnId;
    String datBanId;
    String tableNumber;
    List<DonMonItemResponse> items;
}
