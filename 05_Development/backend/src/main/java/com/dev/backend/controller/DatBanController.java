package com.dev.backend.controller;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanChangeTableRequest;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.request.DatBanStatusRequest;
import com.dev.backend.dto.request.ThanhToanPhienBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.dto.response.MyDiningReservationResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.DatBanService;
import com.dev.backend.service.HoaDonPhienBanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/dat-ban")
@RequiredArgsConstructor
@Tag(name = "Đặt bàn", description = "Đặt bàn và vận hành phiên bàn nhà hàng")
public class DatBanController {

    private final DatBanService datBanService;
    private final HoaDonPhienBanService hoaDonPhienBanService;

    @PostMapping
    @Operation(summary = "Tạo đặt bàn và tự động gán bàn theo UC12")
    public ResponseEntity<BaseResponse<DatBanResponse>> createReservation(
            @Valid @RequestBody DatBanRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        boolean staffRequest = userDetails != null && userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_FNB_STAFF")
                        || authority.equals("ROLE_MANAGER")
                        || authority.equals("ROLE_ADMIN"));
        BaseResponse<DatBanResponse> response = datBanService.createReservation(
                request,
                nguoiDungId,
                staffRequest);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Danh sách đặt bàn theo ngày và trạng thái dành cho nhân viên")
    public ResponseEntity<BaseResponse<Page<DatBanResponse>>> getStaffReservations(
            @RequestParam(required = false) LocalDate reservationDate,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate,
            @RequestParam(required = false) TableReservationStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        return ResponseEntity.ok(datBanService.getStaffReservations(
                startDate != null ? startDate : reservationDate,
                endDate != null ? endDate : reservationDate,
                status,
                keyword,
                PageRequest.of(safePage, safeSize)));
    }

    /** @trace UC12 - Khách chỉ xem đặt bàn có nguoi_dung_id trùng JWT hiện tại. */
    @GetMapping("/my")
    @Operation(summary = "Lịch sử đặt bàn của tài khoản hiện tại")
    public ResponseEntity<BaseResponse<Page<MyDiningReservationResponse>>> getMyReservations(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        BaseResponse<Page<MyDiningReservationResponse>> response = datBanService.getMyReservations(
                userDetails != null ? userDetails.getId() : null,
                PageRequest.of(safePage, safeSize));
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Cập nhật trạng thái đặt bàn theo UC25")
    public ResponseEntity<BaseResponse<DatBanResponse>> updateReservationStatus(
            @PathVariable String id,
            @Valid @RequestBody DatBanStatusRequest request) {
        TableReservationStatus targetStatus = request.getStatus();
        String cancellationReason = request.getCancellationReason();
        BaseResponse<DatBanResponse> response = datBanService.updateReservationStatus(
                id,
                targetStatus,
                cancellationReason);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PatchMapping("/{id}/table")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Đổi bàn cho lượt đặt bàn theo UC25")
    public ResponseEntity<BaseResponse<DatBanResponse>> changeTable(
            @PathVariable String id,
            @Valid @RequestBody DatBanChangeTableRequest request) {
        String banAnId = request.getBanAnId();
        BaseResponse<DatBanResponse> response = datBanService.changeTable(id, banAnId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @GetMapping("/{datBanId}/invoice")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Xem hóa đơn tổng hợp theo phiên bàn")
    public ResponseEntity<BaseResponse<HoaDonPhienBanResponse>> getSessionInvoice(
            @PathVariable String datBanId) {
        BaseResponse<HoaDonPhienBanResponse> response = hoaDonPhienBanService.getInvoice(datBanId);
        return ResponseEntity.status(response.getCode()).body(response);
    }

    @PostMapping("/{datBanId}/invoice/payment")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Thanh toán hóa đơn phiên bàn: CASH/CARD ghi nhận ngay, BANK_TRANSFER tạo mã VietQR SePay")
    public ResponseEntity<BaseResponse<HoaDonPhienBanResponse>> paySessionInvoice(
            @PathVariable String datBanId,
            @Valid @RequestBody ThanhToanPhienBanRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        return ResponseEntity.ok(hoaDonPhienBanService.thanhToan(datBanId, request.getMethod(), nguoiDungId));
    }

    @PostMapping("/{datBanId}/invoice/charge-to-room")
    @PreAuthorize("hasAnyRole('FNB_STAFF','MANAGER','ADMIN')")
    @Operation(summary = "Ghi nợ hóa đơn phiên bàn vào folio phòng của khách đang lưu trú")
    public ResponseEntity<BaseResponse<HoaDonPhienBanResponse>> chargeSessionInvoiceToRoom(
            @PathVariable String datBanId,
            @RequestBody(required = false) com.dev.backend.dto.request.GhiNoPhienBanRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        String nguoiDungId = userDetails != null ? userDetails.getId() : null;
        String datPhongId = request != null ? request.getDatPhongId() : null;
        return ResponseEntity.ok(hoaDonPhienBanService.ghiNoPhong(datBanId, datPhongId, nguoiDungId));
    }

}
