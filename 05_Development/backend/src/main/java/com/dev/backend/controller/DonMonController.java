package com.dev.backend.controller;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.request.DonMonStatusRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.dto.response.MyDiningOrderResponse;
import com.dev.backend.dto.response.RoomServiceStayResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DonMonService;
import com.dev.backend.service.KotRealtimeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/don-mon")
@Tag(name = "Don mon", description = "Dat mon an cho Room Service va Dine-in")
public class DonMonController {

    private final DonMonService donMonService;
    private final KotRealtimeService kotRealtimeService;

    public DonMonController(DonMonService donMonService, KotRealtimeService kotRealtimeService) {
        this.donMonService = donMonService;
        this.kotRealtimeService = kotRealtimeService;
    }

    @PostMapping
    @Operation(summary = "Dat mon an theo UC11")
    public ResponseEntity<BaseResponse<DonMonResponse>> placeOrder(
            @RequestBody DonMonRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = currentUserId(userDetails);
        BaseResponse<DonMonResponse> response = donMonService.placeOrder(request, nguoiDungId, isStaff(userDetails));
        return ResponseEntity.status(responseCode(response)).body(response);
    }

    @GetMapping("/kitchen")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Danh sach order cho Kitchen Dashboard")
    public ResponseEntity<BaseResponse<Page<DonMonResponse>>> getKitchenOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) OrderType orderType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate orderedDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        return ResponseEntity.ok(donMonService.getKitchenOrders(status, orderType, keyword, orderedDate, page, size));
    }

    @GetMapping("/billing")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Danh sach don mon da phuc vu cho man hinh thanh toan F&B")
    public ResponseEntity<BaseResponse<Page<DonMonResponse>>> getBillingOrders(
            @RequestParam(required = false) OrderType orderType,
            @RequestParam(required = false) Boolean folioCharged,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        return ResponseEntity.ok(donMonService.getBillingOrders(orderType, folioCharged, keyword, page, size));
    }

    /** @trace UC11 | GET /api/don-mon/room-service/stays */
    @GetMapping("/room-service/stays")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Phong dang luu tru de tao Room Service")
    public ResponseEntity<BaseResponse<List<RoomServiceStayResponse>>> getRoomServiceStays() {
        return ResponseEntity.ok(donMonService.getRoomServiceStays());
    }

    /** @trace UC11 - Khách chỉ xem KOT gắn trực tiếp với tài khoản theo JWT. */
    @GetMapping("/my")
    @Operation(summary = "Lịch sử đơn món của tài khoản hiện tại")
    public ResponseEntity<BaseResponse<Page<MyDiningOrderResponse>>> getMyDiningOrders(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        BaseResponse<Page<MyDiningOrderResponse>> response = donMonService.getMyDiningOrders(
                currentUserId(userDetails), page, size);
        return ResponseEntity.status(responseCode(response)).body(response);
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
        String nguoiDungId = currentUserId(userDetails);
        OrderStatus targetStatus = requestStatus(request);
        String cancellationReason = requestCancellationReason(request);
        BaseResponse<DonMonResponse> response = donMonService.updateStatus(
                id, targetStatus, cancellationReason, nguoiDungId);
        return ResponseEntity.status(responseCode(response)).body(response);
    }

    @PostMapping("/{id}/charge-to-room")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Day don mon da SERVED vao guest folio theo UC14")
    public ResponseEntity<BaseResponse<DonMonResponse>> chargeToRoom(
            @PathVariable String id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = currentUserId(userDetails);
        BaseResponse<DonMonResponse> response = donMonService.chargeToRoom(id, nguoiDungId);
        return ResponseEntity.status(responseCode(response)).body(response);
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

    private String currentUserId(CustomUserDetails userDetails) {
        return readField(userDetails, "id", String.class);
    }

    private OrderStatus requestStatus(DonMonStatusRequest request) {
        return readField(request, "status", OrderStatus.class);
    }

    private String requestCancellationReason(DonMonStatusRequest request) {
        return readField(request, "cancellationReason", String.class);
    }

    private int responseCode(BaseResponse<?> response) {
        Integer code = readField(response, "code", Integer.class);
        return code != null ? code : 200;
    }

    private <T> T readField(Object source, String fieldName, Class<T> targetType) {
        if (source == null) {
            return null;
        }
        try {
            Field field = source.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(source);
            return targetType.isInstance(value) ? targetType.cast(value) : null;
        } catch (ReflectiveOperationException ex) {
            return null;
        }
    }
}
