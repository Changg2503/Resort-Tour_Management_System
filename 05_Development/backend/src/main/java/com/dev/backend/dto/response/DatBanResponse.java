package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.TableReservationStatus;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DatBanResponse {
    String id;
    String banAnId;
    String preferredZone;
    String tableNumber;
    Integer capacity;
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
    String activeSlot;
}
