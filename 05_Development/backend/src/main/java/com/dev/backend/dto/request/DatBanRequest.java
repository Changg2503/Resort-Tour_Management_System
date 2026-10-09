package com.dev.backend.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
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
    String preferredZone;
    LocalDate reservationDate;
    @JsonFormat(pattern = "HH:mm[:ss]")
    LocalTime slotStart;
    @JsonFormat(pattern = "HH:mm[:ss]")
    LocalTime slotEnd;
    Integer partySize;
    String contactName;
    String contactPhone;
    String note;
}
