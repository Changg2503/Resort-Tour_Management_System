package com.dev.backend.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DatBanRequest {
    String banAnId;
    LocalDate reservationDate;
    LocalTime slotStart;
    LocalTime slotEnd;
    Integer partySize;
    String contactName;
    String contactPhone;
    String note;
}
