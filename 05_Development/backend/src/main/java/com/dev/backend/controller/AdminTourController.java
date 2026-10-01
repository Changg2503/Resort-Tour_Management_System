package com.dev.backend.controller;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.dto.request.LichKhoiHanhRequest;
import com.dev.backend.dto.request.TourRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DatTourResponse;
import com.dev.backend.dto.response.HuongDanVienResponse;
import com.dev.backend.dto.response.LichKhoiHanhResponse;
import com.dev.backend.dto.response.TourResponse;
import com.dev.backend.service.AdminTourService;
import com.dev.backend.service.TourService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * UC04 — Tour Catalog Management: Admin / Manager quản lý tour, lịch khởi hành
 * và xem danh sách khách đã đặt tour.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Quan tri Tour", description = "UC04 CRUD tour, lich khoi hanh, danh sach khach dat tour")
public class AdminTourController {

    private final AdminTourService adminTourService;
    private final TourService tourService;

    // ── Tour ───────────────────────────────────────────────────────────────

    @GetMapping("/tours")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','TOUR_GUIDE')")
    @Operation(summary = "Danh sach tour (ca tour ngung ban)")
    public ResponseEntity<BaseResponsePaging<TourResponse>> getDanhSachTour(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(adminTourService.getDanhSachTour(keyword, active, page, size));
    }

    @GetMapping("/tours/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','TOUR_GUIDE')")
    @Operation(summary = "Chi tiet tour kem toan bo lich khoi hanh")
    public ResponseEntity<TourResponse> getChiTietTour(@PathVariable String id) {
        return ResponseEntity.ok(adminTourService.getChiTietTour(id));
    }

    @PostMapping("/tours")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Tao tour")
    public ResponseEntity<TourResponse> taoTour(@Valid @RequestBody TourRequest request) {
        return ResponseEntity.ok(adminTourService.taoTour(request));
    }

    @PutMapping("/tours/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Cap nhat tour")
    public ResponseEntity<TourResponse> capNhatTour(@PathVariable String id,
                                                    @Valid @RequestBody TourRequest request) {
        return ResponseEntity.ok(adminTourService.capNhatTour(id, request));
    }

    @PatchMapping("/tours/{id}/active")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Bat / tat mo ban tour")
    public ResponseEntity<TourResponse> capNhatTrangThaiBan(@PathVariable String id,
                                                            @RequestParam boolean active) {
        return ResponseEntity.ok(adminTourService.capNhatTrangThaiBan(id, active));
    }

    @DeleteMapping("/tours/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Xoa tour (chi khi chua co booking - BR-BIZ-09)")
    public ResponseEntity<Void> xoaTour(@PathVariable String id) {
        adminTourService.xoaTour(id);
        return ResponseEntity.noContent().build();
    }

    // ── Lịch khởi hành ─────────────────────────────────────────────────────

    @PostMapping("/tours/{tourId}/departures")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Them lich khoi hanh")
    public ResponseEntity<LichKhoiHanhResponse> taoLichKhoiHanh(@PathVariable String tourId,
                                                                @Valid @RequestBody LichKhoiHanhRequest request) {
        return ResponseEntity.ok(adminTourService.taoLichKhoiHanh(tourId, request));
    }

    @PutMapping("/tour-departures/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Cap nhat lich khoi hanh / phan cong HDV")
    public ResponseEntity<LichKhoiHanhResponse> capNhatLichKhoiHanh(@PathVariable String id,
                                                                    @Valid @RequestBody LichKhoiHanhRequest request) {
        return ResponseEntity.ok(adminTourService.capNhatLichKhoiHanh(id, request));
    }

    @DeleteMapping("/tour-departures/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Xoa lich khoi hanh (chi khi chua co booking)")
    public ResponseEntity<Void> xoaLichKhoiHanh(@PathVariable String id) {
        adminTourService.xoaLichKhoiHanh(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tour-guides")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Danh sach huong dan vien de phan cong")
    public ResponseEntity<List<HuongDanVienResponse>> getDanhSachHuongDanVien() {
        return ResponseEntity.ok(adminTourService.getDanhSachHuongDanVien());
    }

    // ── Khách đặt tour ─────────────────────────────────────────────────────

    @GetMapping("/tour-bookings")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','TOUR_GUIDE')")
    @Operation(summary = "Danh sach khach da dat tour (loc theo tour/lich/trang thai/ngay/tu khoa)")
    public ResponseEntity<BaseResponsePaging<DatTourResponse>> getDanhSachKhachDatTour(
            @RequestParam(required = false) String tourId,
            @RequestParam(required = false) String lichId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminTourService.getDanhSachKhachDatTour(
                tourId, lichId, status, fromDate, toDate, keyword, page, size));
    }

    @GetMapping("/tour-bookings/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','TOUR_GUIDE')")
    @Operation(summary = "Chi tiet booking tour")
    public ResponseEntity<DatTourResponse> getChiTietBooking(@PathVariable String id) {
        return ResponseEntity.ok(adminTourService.getChiTietBooking(id));
    }

    /** Hủy booking sẽ hoàn chỗ và ghi dòng đối ứng vào folio nếu đã Charge to Room. */
    @PatchMapping("/tour-bookings/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "Cap nhat trang thai booking tour (CONFIRMED/COMPLETED/CANCELLED/NO_SHOW)")
    public ResponseEntity<DatTourResponse> capNhatTrangThaiBooking(@PathVariable String id,
                                                                   @RequestParam BookingStatus status) {
        return ResponseEntity.ok(tourService.adminCapNhatTrangThai(id, status));
    }
}
