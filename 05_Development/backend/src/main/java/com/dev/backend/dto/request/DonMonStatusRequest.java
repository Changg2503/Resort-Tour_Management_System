package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.OrderStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DonMonStatusRequest {
    OrderStatus status;
    String cancellationReason;
}
