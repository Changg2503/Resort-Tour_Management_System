package com.dev.backend.controller;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.request.DonMonStatusRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DonMonService;
import com.dev.backend.service.KotRealtimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/don-mon")
@RequiredArgsConstructor
@Tag(name = "Don mon", description = "Dat mon an cho Room Service va Dine-in")
public class DonMonController {

    private final DonMonService donMonService;
    private final KotRealtimeService kotRealtimeService;

    @PostMapping
    @Operation(summary = "Dat mon an theo UC11")
    public ResponseEntity<BaseResponse<DonMonResponse>> placeOrder(
            @RequestBody DonMonRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        BaseResponse<DonMonResponse> response = donMonService.placeOrder(request, nguoiDungId, isStaff(userDetails));
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping("/kitchen")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Danh sach order cho Kitchen Dashboard")
    public ResponseEntity<BaseResponse<Page<DonMonResponse>>> getKitchenOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) OrderType orderType,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        return ResponseEntity.ok(donMonService.getKitchenOrders(status, orderType, keyword, page, size));
    }

    @GetMapping("/kitchen/stream")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "SSE stream thong bao KOT moi/cap nhat")
    public SseEmitter streamKitchenOrders() {
        return kotRealtimeService.subscribe();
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
        BaseResponse<DonMonResponse> response = donMonService.updateStatus(id, targetStatus, nguoiDungId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PostMapping("/{id}/charge-to-room")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Day don mon da SERVED vao guest folio theo UC14")
    public ResponseEntity<BaseResponse<DonMonResponse>> chargeToRoom(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        BaseResponse<DonMonResponse> response = donMonService.chargeToRoom(id, nguoiDungId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    private boolean isStaff(CustomUserDetails userDetails) {
        if (userDetails == null) {
            return false;
        }
        return userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_FNB_STAFF")
                        || role.equals("ROLE_MANAGER")
                        || role.equals("ROLE_ADMIN"));
    }
}
