package com.dev.backend.controller;

import com.dev.backend.dto.request.BanAnAvailabilityRequest;
import com.dev.backend.dto.request.BanAnRequest;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.service.BanAnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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

    /** @trace UC12 - Khách vãng lai chỉ nhận tên khu vực, không nhận dữ liệu quản trị bàn. */
    @GetMapping("/zones")
    @Operation(summary = "Danh sach khu vuc dat ban cong khai")
    public ResponseEntity<BaseResponse<List<String>>> getActiveZones() {
        return ResponseEntity.ok(banAnService.getActiveZones());
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Danh sach ban cho quan tri, bao gom inactive")
    public ResponseEntity<BaseResponse<List<BanAnResponse>>> getAdminTables() {
        return ResponseEntity.ok(banAnService.getAdminTables());
    }

    @GetMapping("/kha-dung")
    @Operation(summary = "Kiem tra ban kha dung theo ngay, gio va so khach")
    public ResponseEntity<BaseResponse<List<BanAnResponse>>> getAvailableTables(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate reservationDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime slotStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime slotEnd,
            @RequestParam Integer partySize,
            @RequestParam(required = false) String preferredZone) {
        BanAnAvailabilityRequest request = BanAnAvailabilityRequest.builder()
                .reservationDate(reservationDate)
                .slotStart(slotStart)
                .slotEnd(slotEnd)
                .partySize(partySize)
                .preferredZone(preferredZone)
                .build();
        return ResponseEntity.ok(banAnService.getAvailableTables(request));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Tao ban an")
    public ResponseEntity<BaseResponse<BanAnResponse>> createTable(@Valid @RequestBody BanAnRequest request) {
        BaseResponse<BanAnResponse> response = banAnService.createTable(request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Cap nhat ban an")
    public ResponseEntity<BaseResponse<BanAnResponse>> updateTable(
            @PathVariable String id,
            @Valid @RequestBody BanAnRequest request) {
        BaseResponse<BanAnResponse> response = banAnService.updateTable(id, request);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    @Operation(summary = "Xoa ban an khi chua co lich su dat ban")
    public ResponseEntity<BaseResponse<Void>> deleteTable(@PathVariable String id) {
        BaseResponse<Void> response = banAnService.deleteTable(id);
        return ResponseEntity.status(response.getCode()).body(response);
    }
}
