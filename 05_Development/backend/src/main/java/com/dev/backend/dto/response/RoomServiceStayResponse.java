package com.dev.backend.dto.response;

import lombok.Builder;
import lombok.Value;

/** @trace UC11 - Phòng thực tế đang lưu trú để nhân viên giao Room Service. */
@Value
@Builder
public class RoomServiceStayResponse {
    String roomId;
    String roomNumber;
}
