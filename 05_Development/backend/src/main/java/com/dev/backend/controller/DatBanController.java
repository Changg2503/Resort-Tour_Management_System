package com.dev.backend.controller;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanChangeTableRequest;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.request.DatBanStatusRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DatBanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/dat-ban")
@RequiredArgsConstructor
@Tag(name = "Dat ban", description = "Dat va huy reservation ban nha hang")
public class DatBanController {

    private final DatBanService datBanService;

    @PostMapping
    @Operation(summary = "Tao reservation ban theo UC12")
    public ResponseEntity<BaseResponse<DatBanResponse>> createReservation(
            @RequestBody DatBanRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        BaseResponse<DatBanResponse> response = datBanService.createReservation(request, nguoiDungId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Huy reservation ban theo UC12")
    public ResponseEntity<BaseResponse<DatBanResponse>> cancelReservation(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        BaseResponse<DatBanResponse> response = datBanService.cancelReservation(id, nguoiDungId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Hostess board: danh sach reservation theo ngay/trang thai")
    public ResponseEntity<BaseResponse<List<DatBanResponse>>> getStaffReservations(
            @RequestParam(required = false) LocalDate reservationDate,
            @RequestParam(required = false) TableReservationStatus status) {
        return ResponseEntity.ok(datBanService.getStaffReservations(reservationDate, status));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Cap nhat trang thai reservation theo UC25")
    public ResponseEntity<BaseResponse<DatBanResponse>> updateReservationStatus(
            @PathVariable String id,
            @RequestBody DatBanStatusRequest request) {
        TableReservationStatus targetStatus = request != null ? request.getStatus() : null;
        BaseResponse<DatBanResponse> response = datBanService.updateReservationStatus(id, targetStatus);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PatchMapping("/{id}/table")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Doi ban cho reservation theo UC25")
    public ResponseEntity<BaseResponse<DatBanResponse>> changeTable(
            @PathVariable String id,
            @RequestBody DatBanChangeTableRequest request) {
        String banAnId = request != null ? request.getBanAnId() : null;
        BaseResponse<DatBanResponse> response = datBanService.changeTable(id, banAnId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PostMapping("/staff/walk-in")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Tao nhanh reservation walk-in va seat khach theo UC25")
    public ResponseEntity<BaseResponse<DatBanResponse>> createWalkInReservation(
            @RequestBody DatBanRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        BaseResponse<DatBanResponse> response = datBanService.createWalkInReservation(request, nguoiDungId);
        return ResponseEntity.status(response.getCode()).body(response);
    }
}
