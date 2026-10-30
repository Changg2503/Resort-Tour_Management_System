package com.dev.backend.controller;

import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.KiemTraCccdRequest;
import com.dev.backend.dto.response.KiemTraCccdResponse;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.service.DatPhongService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dat-phong")
@RequiredArgsConstructor
public class DatPhongController {

    private final DatPhongService datPhongService;

    @PostMapping
    public ResponseEntity<DatPhongResponse> taoDatPhong(
            @Valid @RequestBody DatPhongCreateRequest request,
            Authentication authentication) {
        String username = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(datPhongService.taoDatPhong(request, username));
    }

    /**
     * @trace UC08, UC09 | Lễ tân tạo đơn đặt phòng trực tiếp tại quầy (Walk-in Desk)
     */
    @PostMapping("/admin/walk-in")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> taoDatPhongTaiQuay(
            @Valid @RequestBody DatPhongCreateRequest request,
            Authentication authentication) {
        String staffUsername = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(datPhongService.taoDatPhongTaiQuay(request, staffUsername));
    }

    @GetMapping("/my-bookings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<DatPhongResponse>> layDanhSachCuaToi(Authentication authentication) {
        return ResponseEntity.ok(datPhongService.layDanhSachDatPhongCuaToi(authentication.getName()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")   // W1-C1/W1-M4: chủ đơn hoặc nhân viên — kiểm tra ở service
    public ResponseEntity<DatPhongResponse> layChiTiet(@PathVariable String id) {
        return ResponseEntity.ok(datPhongService.layChiTietDatPhong(id));
    }

    /**
     * @trace UC08, UC09 | Lễ tân/Quản lý xem danh sách đặt phòng có phân trang và tìm kiếm
     */
    @GetMapping("/admin/all")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<BaseResponsePaging<DatPhongResponse>> layTatCaDatPhongAdmin(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(datPhongService.layTatCaDatPhongAdmin(page, size, search, status));
    }

    @PostMapping("/admin/{id}/check-in")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> checkIn(
            @PathVariable String id,
            @Valid @RequestBody CheckInRequest request) {
        return ResponseEntity.ok(datPhongService.checkInLuuTru(id, request));
    }

    /** Đối chiếu CCCD/Hộ chiếu người đặt trước khi check-in; khác số đã lưu -> FE hỏi lễ tân xác nhận đổi. */
    @PostMapping("/admin/{id}/kiem-tra-cccd")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<KiemTraCccdResponse> kiemTraCccd(
            @PathVariable String id,
            @Valid @RequestBody KiemTraCccdRequest request) {
        return ResponseEntity.ok(datPhongService.kiemTraCccdCheckIn(id, request));
    }

    /**
     * PAY-07: lễ tân xác nhận đã thu đủ 100% tại quầy (tiền mặt / thẻ). Đơn online được xác nhận tự động
     * khi SePay báo nhận tiền — không có đường nào xác nhận đơn mà không ghi nhận thanh toán.
     */
    @PostMapping("/admin/{id}/xac-nhan")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> xacNhanThanhToanTaiQuay(
            @PathVariable String id,
            @RequestParam(defaultValue = "CASH") PaymentMethod method) {
        return ResponseEntity.ok(datPhongService.xacNhanThanhToanTaiQuay(id, method));
    }

    @PostMapping("/admin/{id}/doi-phong")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> doiPhong(
            @PathVariable String id,
            @RequestParam String phongMoiId) {
        return ResponseEntity.ok(datPhongService.doiPhongLuuTru(id, phongMoiId));
    }

    @PostMapping("/admin/{id}/check-out")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> checkOutAdmin(@PathVariable String id) {
        return ResponseEntity.ok(datPhongService.checkOutLuuTru(id));
    }

    @PostMapping("/{id}/check-out-guest")
    @PreAuthorize("isAuthenticated()")   // W1-C1/W1-M4: chủ đơn hoặc nhân viên — kiểm tra ở service
    public ResponseEntity<DatPhongResponse> checkOutGuest(@PathVariable String id) {
        return ResponseEntity.ok(datPhongService.checkOutLuuTru(id));
    }

    @PostMapping("/admin/{id}/no-show")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> danhDauNoShow(@PathVariable String id) {
        return ResponseEntity.ok(datPhongService.danhDauNoShow(id));
    }

    @PutMapping("/{id}/sua-pending")
    @PreAuthorize("isAuthenticated()")   // W1-C1/W1-M4: chủ đơn hoặc nhân viên — kiểm tra ở service
    public ResponseEntity<DatPhongResponse> suaDatPhongPending(
            @PathVariable String id,
            @Valid @RequestBody DatPhongCreateRequest request) {
        return ResponseEntity.ok(datPhongService.suaDatPhongPending(id, request));
    }

    @PutMapping("/admin/{id}")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    public ResponseEntity<DatPhongResponse> capNhatDatPhongAdmin(
            @PathVariable String id,
            @Valid @RequestBody DatPhongCreateRequest request) {
        return ResponseEntity.ok(datPhongService.capNhatDatPhongAdmin(id, request));
    }

    // Không có endpoint hủy đơn: dự án không hỗ trợ hủy / hoàn tiền. Đơn chờ thanh toán quá hạn
    // do hệ thống tự hủy (PaymentExpiryScheduler).
}
