package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.OrderType;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DonMonRequest {
    OrderType orderType;
    String datPhongId;
    String bookingCode;
    String banAnId;
    String datBanId;
    Boolean chargeToRoom;
    String note;
    List<DonMonItemRequest> items;
}
