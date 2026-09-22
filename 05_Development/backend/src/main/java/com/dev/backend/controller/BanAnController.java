package com.dev.backend.controller;

import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.service.BanAnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/ban-an")
@RequiredArgsConstructor
@Tag(name = "Ban an", description = "Doc thong tin ban nha hang")
public class BanAnController {

    private final BanAnService banAnService;

    @GetMapping
    @Operation(summary = "Danh sach ban dang hoat dong")
    public ResponseEntity<BaseResponse<List<BanAnResponse>>> getTables() {
        return ResponseEntity.ok(banAnService.getActiveTables());
    }

    @GetMapping("/kha-dung")
    @Operation(summary = "Kiem tra ban kha dung theo ngay, gio va so khach")
    public ResponseEntity<BaseResponse<List<BanAnResponse>>> getAvailableTables(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reservationDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime slotStart,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime slotEnd,
            @RequestParam Integer partySize) {
        BanAnAvailabilityRequest request = BanAnAvailabilityRequest.builder()
                .reservationDate(reservationDate)
                .slotStart(slotStart)
                .slotEnd(slotEnd)
                .partySize(partySize)
                .build();
        return ResponseEntity.ok(banAnService.getAvailableTables(request));
    }
}
