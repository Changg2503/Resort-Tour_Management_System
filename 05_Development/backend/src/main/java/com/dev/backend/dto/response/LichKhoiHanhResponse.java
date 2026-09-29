package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.DepartureStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
public class LichKhoiHanhResponse {
    private String id;
    private String tourName;
    private LocalDate departureDate;
    private LocalTime departureTime;
    private Integer capacity;
    private Integer bookedSeats;
    private Integer availableSlots;   // capacity - bookedSeats
    private DepartureStatus status;
    private String guideName;          // BR-LEGAL-17: Thông tin HDV
    private String guideId;
}
