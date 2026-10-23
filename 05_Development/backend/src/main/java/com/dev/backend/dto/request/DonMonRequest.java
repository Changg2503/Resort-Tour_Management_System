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
    /** UC11: phòng thực tế nhân viên chọn để giao Room Service; backend tự xác minh lượt lưu trú. */
    String roomId;
    /** PAY-11: nhân viên order room service hộ khách theo số phòng (khách có hoặc không có tài khoản). */
    String roomNumber;
    String banAnId;
    String datBanId;
    Boolean chargeToRoom;
    String note;
    List<DonMonItemRequest> items;
}
