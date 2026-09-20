package com.dev.backend.controller;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.request.DonMonStatusRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DonMonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/don-mon")
@RequiredArgsConstructor
@Tag(name = "Don mon", description = "Dat mon an cho Room Service va Dine-in")
public class DonMonController {

    private final DonMonService donMonService;

    @PostMapping
    @Operation(summary = "Dat mon an theo UC11")
    public ResponseEntity<BaseResponse<DonMonResponse>> placeOrder(
            @RequestBody DonMonRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        return ResponseEntity.ok(donMonService.placeOrder(request, nguoiDungId));
    }

    @GetMapping("/kitchen")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Danh sach order cho Kitchen Dashboard")
    public ResponseEntity<BaseResponse<List<DonMonResponse>>> getKitchenOrders(
            @RequestParam(required = false) OrderStatus status) {
        return ResponseEntity.ok(donMonService.getKitchenOrders(status));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Cap nhat trang thai KOT")
    public ResponseEntity<BaseResponse<DonMonResponse>> updateStatus(
            @PathVariable String id,
            @RequestBody DonMonStatusRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        OrderStatus targetStatus = request != null ? request.getStatus() : null;
        return ResponseEntity.ok(donMonService.updateStatus(id, targetStatus, nguoiDungId));
    }

    @PostMapping("/{id}/charge-to-room")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Day don mon da SERVED vao guest folio theo UC14")
    public ResponseEntity<BaseResponse<DonMonResponse>> chargeToRoom(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        return ResponseEntity.ok(donMonService.chargeToRoom(id, nguoiDungId));
    }
}
