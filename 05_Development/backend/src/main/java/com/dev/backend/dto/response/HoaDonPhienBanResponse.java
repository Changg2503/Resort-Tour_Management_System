package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.InvoiceStatus;
import com.dev.backend.constant.enums.TableReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HoaDonPhienBanResponse {
    private String id;
    private String datBanId;
    private String invoiceNumber;
    private InvoiceStatus status;
    private TableReservationStatus sessionStatus;
    private BigDecimal totalAmount;
    private LocalDate reservationDate;
    private LocalTime slotStart;
    private LocalTime slotEnd;
    private String tableNumber;
    private String zone;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<HoaDonPhienBanKotResponse> kots;
}
