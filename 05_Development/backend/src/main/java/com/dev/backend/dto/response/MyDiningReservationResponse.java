package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.TableReservationStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** @trace UC12 - Lịch sử đặt bàn chỉ dành cho đúng chủ tài khoản. */
@Value
@Builder
public class MyDiningReservationResponse {
    String tableNumber;
    String zone;
    LocalDate reservationDate;
    LocalTime slotStart;
    LocalTime slotEnd;
    Integer partySize;
    String contactName;
    String contactPhone;
    String contactEmail;
    TableReservationStatus status;
    String note;
    LocalDateTime createdAt;
}
